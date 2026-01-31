package com.bhanu.zorvyn.controller;

import com.bhanu.zorvyn.domain.ComplianceRule;
import com.bhanu.zorvyn.domain.CountryRisk;
import com.bhanu.zorvyn.domain.PurposeCode;
import com.bhanu.zorvyn.domain.SystemConfig;
import com.bhanu.zorvyn.repository.ComplianceRuleRepository;
import com.bhanu.zorvyn.repository.CountryRiskRepository;
import com.bhanu.zorvyn.repository.PurposeCodeRepository;
import com.bhanu.zorvyn.repository.SystemConfigRepository;
import com.bhanu.zorvyn.service.DynamicConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.Instant;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Administrative APIs for dynamic configuration management")
@SecurityRequirement(name = "bearerAuth")
public class AdminController {

    private final DynamicConfigService dynamicConfigService;
    private final ComplianceRuleRepository complianceRuleRepository;
    private final CountryRiskRepository countryRiskRepository;
    private final PurposeCodeRepository purposeCodeRepository;
    private final SystemConfigRepository systemConfigRepository;

    @GetMapping("/config")
    @Operation(summary = "Get all active configurations")
    public Flux<SystemConfig> getAllConfigs() {
        return systemConfigRepository.findByActiveTrue();
    }

    @GetMapping("/config/{key}")
    @Operation(summary = "Get configuration by key")
    public Mono<SystemConfig> getConfig(@PathVariable String key) {
        return systemConfigRepository.findByConfigKeyAndActiveTrue(key);
    }

    @PutMapping("/config/{key}")
    @Operation(summary = "Update configuration value")
    public Mono<Void> updateConfig(
            @PathVariable String key,
            @RequestBody ConfigUpdateRequest request,
            @RequestHeader("X-Admin-Id") String adminId) {
        log.info("Updating config {} to {} by admin {}", key, request.getValue(), adminId);
        return dynamicConfigService.updateConfig(key, request.getValue(), adminId);
    }

    @PostMapping("/config")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create new configuration")
    public Mono<SystemConfig> createConfig(@Valid @RequestBody SystemConfig config) {
        config.setCreatedAt(Instant.now());
        config.setUpdatedAt(Instant.now());
        config.setActive(true);
        return systemConfigRepository.save(config);
    }

    @GetMapping("/lrs-limit")
    @Operation(summary = "Get current LRS limit")
    public Mono<BigDecimal> getLrsLimit() {
        return dynamicConfigService.getLrsAnnualLimit();
    }

    @PutMapping("/lrs-limit")
    @Operation(summary = "Update LRS annual limit")
    public Mono<Void> updateLrsLimit(
            @RequestBody LrsLimitUpdateRequest request,
            @RequestHeader("X-Admin-Id") String adminId) {
        log.info("Updating LRS limit to ${} by admin {} (RBI Circular: {})", 
            request.getLimitUsd(), adminId, request.getRbiCircularRef());
        return dynamicConfigService.updateConfig(
            SystemConfig.LRS_ANNUAL_LIMIT_USD, 
            request.getLimitUsd().toString(),
            adminId);
    }

    // ==================== COUNTRY RISK MANAGEMENT ====================

    @GetMapping("/countries")
    @Operation(summary = "Get all country risk configurations")
    public Flux<CountryRisk> getAllCountries() {
        return countryRiskRepository.findByActiveTrue();
    }

    @GetMapping("/countries/{countryCode}")
    @Operation(summary = "Get country risk by code")
    public Mono<CountryRisk> getCountry(@PathVariable String countryCode) {
        return countryRiskRepository.findByCountryCodeAndActiveTrue(countryCode.toUpperCase());
    }

    @GetMapping("/countries/high-risk")
    @Operation(summary = "Get all high-risk countries (FATF grey/black list)")
    public Flux<CountryRisk> getHighRiskCountries() {
        return dynamicConfigService.getHighRiskCountries();
    }

    @PostMapping("/countries")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add new country risk configuration")
    public Mono<CountryRisk> addCountry(@Valid @RequestBody CountryRisk countryRisk) {
        countryRisk.setCountryCode(countryRisk.getCountryCode().toUpperCase());
        countryRisk.setCreatedAt(Instant.now());
        countryRisk.setUpdatedAt(Instant.now());
        countryRisk.setActive(true);
        log.info("Adding country risk config for: {}", countryRisk.getCountryCode());
        return countryRiskRepository.save(countryRisk);
    }

    @PutMapping("/countries/{countryCode}")
    @Operation(summary = "Update country risk configuration")
    public Mono<CountryRisk> updateCountry(
            @PathVariable String countryCode,
            @Valid @RequestBody CountryRisk countryRisk) {
        return countryRiskRepository.findByCountryCodeAndActiveTrue(countryCode.toUpperCase())
            .flatMap(existing -> {
                existing.setFatfStatus(countryRisk.getFatfStatus());
                existing.setRiskScore(countryRisk.getRiskScore());
                existing.setRiskLevel(countryRisk.getRiskLevel());
                existing.setSanctioned(countryRisk.isSanctioned());
                existing.setSanctionType(countryRisk.getSanctionType());
                existing.setMaxTransactionUsd(countryRisk.getMaxTransactionUsd());
                existing.setRequiresEnhancedDueDiligence(countryRisk.isRequiresEnhancedDueDiligence());
                existing.setRequiredDocuments(countryRisk.getRequiredDocuments());
                existing.setUpdatedAt(Instant.now());
                existing.setNotes(countryRisk.getNotes());
                return countryRiskRepository.save(existing);
            })
            .doOnSuccess(c -> log.info("Updated country risk for: {}", countryCode));
    }

    @PutMapping("/countries/{countryCode}/fatf-status")
    @Operation(summary = "Update country FATF status")
    public Mono<Void> updateFatfStatus(
            @PathVariable String countryCode,
            @RequestBody FatfStatusUpdateRequest request) {
        log.info("Updating FATF status for {} to {} (risk: {})", 
            countryCode, request.getStatus(), request.getRiskScore());
        return dynamicConfigService.updateCountryFatfStatus(
            countryCode.toUpperCase(), 
            request.getStatus(), 
            request.getRiskScore());
    }

    // ==================== PURPOSE CODE MANAGEMENT ====================

    @GetMapping("/purpose-codes")
    @Operation(summary = "Get all active purpose codes")
    public Flux<PurposeCode> getAllPurposeCodes() {
        return purposeCodeRepository.findByActiveTrue();
    }

    @GetMapping("/purpose-codes/{code}")
    @Operation(summary = "Get purpose code by code")
    public Mono<PurposeCode> getPurposeCode(@PathVariable String code) {
        return purposeCodeRepository.findByCodeAndActiveTrue(code.toUpperCase());
    }

    @PostMapping("/purpose-codes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add new purpose code")
    public Mono<PurposeCode> addPurposeCode(@Valid @RequestBody PurposeCode purposeCode) {
        purposeCode.setCode(purposeCode.getCode().toUpperCase());
        purposeCode.setCreatedAt(Instant.now());
        purposeCode.setUpdatedAt(Instant.now());
        purposeCode.setActive(true);
        log.info("Adding purpose code: {}", purposeCode.getCode());
        return purposeCodeRepository.save(purposeCode);
    }

    @PutMapping("/purpose-codes/{code}")
    @Operation(summary = "Update purpose code")
    public Mono<PurposeCode> updatePurposeCode(
            @PathVariable String code,
            @Valid @RequestBody PurposeCode purposeCode) {
        return purposeCodeRepository.findByCodeAndActiveTrue(code.toUpperCase())
            .flatMap(existing -> {
                existing.setDescription(purposeCode.getDescription());
                existing.setFullDescription(purposeCode.getFullDescription());
                existing.setRequiresDocumentation(purposeCode.isRequiresDocumentation());
                existing.setRequiredDocuments(purposeCode.getRequiredDocuments());
                existing.setMaxAmountUsd(purposeCode.getMaxAmountUsd());
                existing.setLrsApplicable(purposeCode.isLrsApplicable());
                existing.setUpdatedAt(Instant.now());
                return purposeCodeRepository.save(existing);
            })
            .doOnSuccess(pc -> log.info("Updated purpose code: {}", code));
    }

    @DeleteMapping("/purpose-codes/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deactivate purpose code")
    public Mono<Void> deactivatePurposeCode(@PathVariable String code) {
        return purposeCodeRepository.findByCodeAndActiveTrue(code.toUpperCase())
            .flatMap(existing -> {
                existing.setActive(false);
                existing.setUpdatedAt(Instant.now());
                return purposeCodeRepository.save(existing);
            })
            .then()
            .doOnSuccess(v -> log.info("Deactivated purpose code: {}", code));
    }

    // ==================== COMPLIANCE RULES MANAGEMENT ====================

    @GetMapping("/rules")
    @Operation(summary = "Get all active compliance rules")
    public Flux<ComplianceRule> getAllRules() {
        return complianceRuleRepository.findByActiveTrue();
    }

    @GetMapping("/rules/{ruleCode}")
    @Operation(summary = "Get compliance rule by code")
    public Mono<ComplianceRule> getRule(@PathVariable String ruleCode) {
        return complianceRuleRepository.findByRuleCodeAndActiveTrue(ruleCode);
    }

    @GetMapping("/rules/type/{ruleType}")
    @Operation(summary = "Get compliance rules by type")
    public Flux<ComplianceRule> getRulesByType(@PathVariable String ruleType) {
        return complianceRuleRepository.findByRuleTypeAndActiveTrue(ruleType);
    }

    @PostMapping("/rules")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add new compliance rule")
    public Mono<ComplianceRule> addRule(@Valid @RequestBody ComplianceRule rule) {
        rule.setCreatedAt(Instant.now());
        rule.setUpdatedAt(Instant.now());
        rule.setActive(true);
        log.info("Adding compliance rule: {}", rule.getRuleCode());
        return complianceRuleRepository.save(rule);
    }

    @PutMapping("/rules/{ruleCode}")
    @Operation(summary = "Update compliance rule")
    public Mono<ComplianceRule> updateRule(
            @PathVariable String ruleCode,
            @Valid @RequestBody ComplianceRule rule) {
        return complianceRuleRepository.findByRuleCodeAndActiveTrue(ruleCode)
            .flatMap(existing -> {
                existing.setRuleName(rule.getRuleName());
                existing.setRuleValue(rule.getRuleValue());
                existing.setNumericValue(rule.getNumericValue());
                existing.setRiskWeight(rule.getRiskWeight());
                existing.setAction(rule.getAction());
                existing.setRequiredDocuments(rule.getRequiredDocuments());
                existing.setRbiReference(rule.getRbiReference());
                existing.setDescription(rule.getDescription());
                existing.setPriority(rule.getPriority());
                existing.setEffectiveFrom(rule.getEffectiveFrom());
                existing.setEffectiveTo(rule.getEffectiveTo());
                existing.setUpdatedAt(Instant.now());
                return complianceRuleRepository.save(existing);
            })
            .doOnSuccess(r -> log.info("Updated compliance rule: {}", ruleCode));
    }

    @DeleteMapping("/rules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deactivate compliance rule")
    public Mono<Void> deactivateRule(@PathVariable Long id) {
        return complianceRuleRepository.deactivateRule(id)
            .doOnSuccess(v -> log.info("Deactivated compliance rule ID: {}", id));
    }

    // ==================== CACHE MANAGEMENT ====================

    @PostMapping("/cache/refresh")
    @Operation(summary = "Refresh all caches")
    public Mono<Void> refreshCaches() {
        log.info("Manual cache refresh triggered");
        return dynamicConfigService.refreshAllCaches();
    }

    @PostMapping("/cache/invalidate")
    @Operation(summary = "Invalidate all caches")
    public Mono<Void> invalidateCaches() {
        log.info("Manual cache invalidation triggered");
        return dynamicConfigService.invalidateAllCaches();
    }

    // ==================== REQUEST DTOs ====================

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConfigUpdateRequest {
        private String value;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LrsLimitUpdateRequest {
        private BigDecimal limitUsd;
        private String rbiCircularRef;
        private String effectiveFrom;
        private String reason;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FatfStatusUpdateRequest {
        private String status;
        private BigDecimal riskScore;
        private String source;
        private String notes;
    }
}
