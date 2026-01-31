package com.bhanu.zorvyn.service;

import com.bhanu.zorvyn.domain.ComplianceRule;
import com.bhanu.zorvyn.domain.CountryRisk;
import com.bhanu.zorvyn.domain.PurposeCode;
import com.bhanu.zorvyn.domain.SystemConfig;
import com.bhanu.zorvyn.repository.ComplianceRuleRepository;
import com.bhanu.zorvyn.repository.CountryRiskRepository;
import com.bhanu.zorvyn.repository.PurposeCodeRepository;
import com.bhanu.zorvyn.repository.SystemConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class DynamicConfigService {

    private final ComplianceRuleRepository complianceRuleRepository;
    private final CountryRiskRepository countryRiskRepository;
    private final PurposeCodeRepository purposeCodeRepository;
    private final SystemConfigRepository systemConfigRepository;
    private final ReactiveRedisTemplate<String, String> redisTemplate;

    // Local cache for frequently accessed configurations
    private final Map<String, BigDecimal> numericConfigCache = new ConcurrentHashMap<>();
    private final Map<String, String> stringConfigCache = new ConcurrentHashMap<>();
    private final Map<String, CountryRisk> countryRiskCache = new ConcurrentHashMap<>();
    private final Map<String, PurposeCode> purposeCodeCache = new ConcurrentHashMap<>();
    private final Map<String, ComplianceRule> complianceRuleCache = new ConcurrentHashMap<>();

    private static final String REDIS_PREFIX_CONFIG = "config:";
    private static final String REDIS_PREFIX_COUNTRY = "country:";
    private static final String REDIS_PREFIX_PURPOSE = "purpose:";
    private static final String REDIS_PREFIX_RULE = "rule:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(5);

    @PostConstruct
    public void initializeCache() {
        log.info("Initializing dynamic configuration cache...");
        refreshAllCaches().subscribe(
            null,
            error -> log.error("Failed to initialize cache", error),
            () -> log.info("Configuration cache initialized successfully")
        );
    }

    @Scheduled(fixedRateString = "${zorvyn.config.cache-refresh-rate:300000}")
    public Mono<Void> refreshAllCaches() {
        log.debug("Refreshing all configuration caches...");
        return Flux.merge(
            refreshSystemConfigCache(),
            refreshCountryRiskCache(),
            refreshPurposeCodeCache(),
            refreshComplianceRuleCache()
        ).then();
    }

    public Mono<BigDecimal> getLrsAnnualLimit() {
        return getNumericConfig(SystemConfig.LRS_ANNUAL_LIMIT_USD)
            .defaultIfEmpty(new BigDecimal("250000")); // Default: $250K
    }

    public Mono<BigDecimal> getFormA2Threshold() {
        return getNumericConfig(SystemConfig.FORM_A2_THRESHOLD_USD)
            .defaultIfEmpty(new BigDecimal("25000")); // Default: $25K
    }

    public Mono<BigDecimal> getHighRiskThreshold() {
        return getNumericConfig(SystemConfig.HIGH_RISK_THRESHOLD)
            .defaultIfEmpty(new BigDecimal("0.7")); // Default: 0.7
    }

    public Mono<BigDecimal> getUsdInrRate() {
        return getNumericConfig(SystemConfig.USD_INR_RATE)
            .defaultIfEmpty(new BigDecimal("83.50")); // Default: ₹83.50
    }

    public Mono<Integer> getRateLimitPerPan() {
        return getNumericConfig(SystemConfig.RATE_LIMIT_PER_PAN)
            .map(BigDecimal::intValue)
            .defaultIfEmpty(100); // Default: 100 requests/min
    }

    public Mono<String> getRegulationVersion() {
        return getStringConfig(SystemConfig.REGULATION_VERSION)
            .defaultIfEmpty("FEMA_2026_v2.1");
    }

    public Mono<CountryRisk> getCountryRisk(String countryCode) {
        // Check local cache first
        CountryRisk cached = countryRiskCache.get(countryCode.toUpperCase());
        if (cached != null) {
            return Mono.just(cached);
        }

        // Check Redis cache
        return redisTemplate.opsForValue()
            .get(REDIS_PREFIX_COUNTRY + countryCode.toUpperCase())
            .flatMap(this::deserializeCountryRisk)
            .switchIfEmpty(
                // Fallback to database
                countryRiskRepository.findActiveByCountryCode(countryCode.toUpperCase(), Instant.now())
                    .doOnNext(risk -> {
                        countryRiskCache.put(countryCode.toUpperCase(), risk);
                        cacheCountryRiskInRedis(risk).subscribe();
                    })
            );
    }

    public Mono<Boolean> isHighRiskCountry(String countryCode) {
        return getCountryRisk(countryCode)
            .map(risk -> "GREY".equals(risk.getFatfStatus()) || "BLACK".equals(risk.getFatfStatus()))
            .defaultIfEmpty(false);
    }

    public Mono<Boolean> isSanctionedCountry(String countryCode) {
        return getCountryRisk(countryCode)
            .map(CountryRisk::isSanctioned)
            .defaultIfEmpty(false);
    }

    public Mono<BigDecimal> getCountryRiskScore(String countryCode) {
        return getCountryRisk(countryCode)
            .map(CountryRisk::getRiskScore)
            .defaultIfEmpty(BigDecimal.ZERO);
    }

    public Flux<CountryRisk> getHighRiskCountries() {
        return countryRiskRepository.findHighRiskCountries(Instant.now());
    }

    public Mono<Void> updateCountryFatfStatus(String countryCode, String newStatus, BigDecimal riskScore) {
        return countryRiskRepository.updateFatfStatus(countryCode, newStatus, riskScore)
            .then(Mono.defer(() -> {
                countryRiskCache.remove(countryCode.toUpperCase());
                return redisTemplate.delete(REDIS_PREFIX_COUNTRY + countryCode.toUpperCase()).then();
            }))
            .doOnSuccess(v -> log.info("Updated FATF status for {} to {} with risk score {}", 
                countryCode, newStatus, riskScore));
    }

    public Mono<PurposeCode> getPurposeCode(String code) {
        PurposeCode cached = purposeCodeCache.get(code.toUpperCase());
        if (cached != null) {
            return Mono.just(cached);
        }

        return purposeCodeRepository.findActiveByCode(code.toUpperCase(), Instant.now())
            .doOnNext(pc -> purposeCodeCache.put(code.toUpperCase(), pc));
    }

    public Mono<Boolean> isValidPurposeCode(String code) {
        return purposeCodeRepository.isValidPurposeCode(code.toUpperCase(), Instant.now());
    }

    public Mono<Boolean> isLrsApplicable(String code) {
        return getPurposeCode(code)
            .map(PurposeCode::isLrsApplicable)
            .defaultIfEmpty(true); // Default: assume LRS applicable
    }

    public Flux<PurposeCode> getAllActivePurposeCodes() {
        return purposeCodeRepository.findAllActive(Instant.now());
    }

    public Flux<ComplianceRule> getActiveComplianceRules() {
        return complianceRuleRepository.findAllActiveRules(Instant.now());
    }

    public Flux<ComplianceRule> getComplianceRulesByType(String ruleType) {
        return complianceRuleRepository.findActiveRulesByType(ruleType, Instant.now());
    }

    public Mono<ComplianceRule> getCurrentLrsLimitRule() {
        return complianceRuleRepository.findCurrentLrsLimitRule(Instant.now());
    }

    public Mono<ComplianceRule> getComplianceRule(String ruleCode) {
        ComplianceRule cached = complianceRuleCache.get(ruleCode);
        if (cached != null) {
            return Mono.just(cached);
        }

        return complianceRuleRepository.findByRuleCodeAndActiveTrue(ruleCode)
            .doOnNext(rule -> complianceRuleCache.put(ruleCode, rule));
    }

    public Mono<BigDecimal> getNumericConfig(String key) {
        BigDecimal cached = numericConfigCache.get(key);
        if (cached != null) {
            return Mono.just(cached);
        }

        return redisTemplate.opsForValue()
            .get(REDIS_PREFIX_CONFIG + key)
            .map(BigDecimal::new)
            .switchIfEmpty(
                systemConfigRepository.findActiveByKey(key, Instant.now())
                    .map(config -> new BigDecimal(config.getConfigValue()))
                    .doOnNext(value -> {
                        numericConfigCache.put(key, value);
                        redisTemplate.opsForValue()
                            .set(REDIS_PREFIX_CONFIG + key, value.toString(), CACHE_TTL)
                            .subscribe();
                    })
            );
    }

    public Mono<String> getStringConfig(String key) {
        String cached = stringConfigCache.get(key);
        if (cached != null) {
            return Mono.just(cached);
        }

        return redisTemplate.opsForValue()
            .get(REDIS_PREFIX_CONFIG + key)
            .switchIfEmpty(
                systemConfigRepository.findActiveByKey(key, Instant.now())
                    .map(SystemConfig::getConfigValue)
                    .doOnNext(value -> {
                        stringConfigCache.put(key, value);
                        redisTemplate.opsForValue()
                            .set(REDIS_PREFIX_CONFIG + key, value, CACHE_TTL)
                            .subscribe();
                    })
            );
    }

    public Mono<Void> updateConfig(String key, String value, String updatedBy) {
        return systemConfigRepository.updateConfigValue(key, value, updatedBy)
            .then(Mono.defer(() -> {
                numericConfigCache.remove(key);
                stringConfigCache.remove(key);
                return redisTemplate.delete(REDIS_PREFIX_CONFIG + key).then();
            }))
            .doOnSuccess(v -> log.info("Configuration {} updated to {} by {}", key, value, updatedBy));
    }

    private Mono<Void> refreshSystemConfigCache() {
        return systemConfigRepository.findByActiveTrue()
            .doOnNext(config -> {
                if ("NUMBER".equals(config.getValueType())) {
                    try {
                        numericConfigCache.put(config.getConfigKey(), new BigDecimal(config.getConfigValue()));
                    } catch (NumberFormatException e) {
                        log.warn("Invalid numeric config value for {}", config.getConfigKey());
                    }
                } else {
                    stringConfigCache.put(config.getConfigKey(), config.getConfigValue());
                }
            })
            .then()
            .doOnSuccess(v -> log.debug("System config cache refreshed"));
    }

    private Mono<Void> refreshCountryRiskCache() {
        countryRiskCache.clear();
        return countryRiskRepository.findByActiveTrue()
            .doOnNext(risk -> countryRiskCache.put(risk.getCountryCode(), risk))
            .then()
            .doOnSuccess(v -> log.debug("Country risk cache refreshed with {} entries", countryRiskCache.size()));
    }

    private Mono<Void> refreshPurposeCodeCache() {
        purposeCodeCache.clear();
        return purposeCodeRepository.findByActiveTrue()
            .doOnNext(pc -> purposeCodeCache.put(pc.getCode(), pc))
            .then()
            .doOnSuccess(v -> log.debug("Purpose code cache refreshed with {} entries", purposeCodeCache.size()));
    }

    private Mono<Void> refreshComplianceRuleCache() {
        complianceRuleCache.clear();
        return complianceRuleRepository.findByActiveTrue()
            .doOnNext(rule -> complianceRuleCache.put(rule.getRuleCode(), rule))
            .then()
            .doOnSuccess(v -> log.debug("Compliance rule cache refreshed with {} entries", complianceRuleCache.size()));
    }

    private Mono<CountryRisk> deserializeCountryRisk(String json) {
        // Simplified - in production, use Jackson ObjectMapper
        return Mono.empty();
    }

    private Mono<Void> cacheCountryRiskInRedis(CountryRisk risk) {
        // Simplified - in production, serialize to JSON
        return redisTemplate.opsForValue()
            .set(REDIS_PREFIX_COUNTRY + risk.getCountryCode(), 
                 risk.getRiskScore().toString(), CACHE_TTL)
            .then();
    }

    public Mono<Void> invalidateAllCaches() {
        numericConfigCache.clear();
        stringConfigCache.clear();
        countryRiskCache.clear();
        purposeCodeCache.clear();
        complianceRuleCache.clear();
        
        return redisTemplate.keys(REDIS_PREFIX_CONFIG + "*")
            .flatMap(redisTemplate::delete)
            .thenMany(redisTemplate.keys(REDIS_PREFIX_COUNTRY + "*"))
            .flatMap(redisTemplate::delete)
            .then()
            .doOnSuccess(v -> log.info("All caches invalidated"));
    }
}
