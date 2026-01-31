package com.bhanu.zorvyn.service;

import com.bhanu.zorvyn.domain.AuditLog;
import com.bhanu.zorvyn.domain.LimitTracker;
import com.bhanu.zorvyn.dto.*;
import com.bhanu.zorvyn.repository.AuditLogRepository;
import com.bhanu.zorvyn.repository.LimitTrackerRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import io.micrometer.core.annotation.Timed;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Month;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ValidationService {

    private final RiskEngine riskEngine;
    private final DynamicConfigService dynamicConfigService;
    private final LimitTrackerRepository limitTrackerRepository;
    private final AuditLogRepository auditLogRepository;
    private final KafkaEventService kafkaEventService;
    private final MeterRegistry meterRegistry;

    // Metrics
    private final Counter validationRequestsTotal;
    private final Counter validationBlockedTotal;
    private final Counter validationApprovedTotal;
    private final Timer validationTimer;

    public ValidationService(
            RiskEngine riskEngine,
            DynamicConfigService dynamicConfigService,
            LimitTrackerRepository limitTrackerRepository,
            AuditLogRepository auditLogRepository,
            KafkaEventService kafkaEventService,
            MeterRegistry meterRegistry) {
        this.riskEngine = riskEngine;
        this.dynamicConfigService = dynamicConfigService;
        this.limitTrackerRepository = limitTrackerRepository;
        this.auditLogRepository = auditLogRepository;
        this.kafkaEventService = kafkaEventService;
        this.meterRegistry = meterRegistry;

        // Initialize metrics
        this.validationRequestsTotal = Counter.builder("zorvyn_validation_requests_total")
            .description("Total validation requests")
            .register(meterRegistry);
        this.validationBlockedTotal = Counter.builder("zorvyn_validation_blocked_total")
            .description("Total blocked transactions")
            .register(meterRegistry);
        this.validationApprovedTotal = Counter.builder("zorvyn_validation_approved_total")
            .description("Total approved transactions")
            .register(meterRegistry);
        this.validationTimer = Timer.builder("zorvyn_validation_duration")
            .description("Validation processing time")
            .register(meterRegistry);
    }

    @Timed(value = "validation.single", description = "Single transaction validation")
    @CircuitBreaker(name = "validationService", fallbackMethod = "validateFallback")
    @RateLimiter(name = "validationRateLimiter")
    @Retry(name = "validationRetry")
    public Mono<ValidateResponse> validate(ValidateRequest request, String clientIp, String userAgent) {
        long startTime = System.currentTimeMillis();
        validationRequestsTotal.increment();

        String txnId = generateTxnId();
        log.info("Starting validation for txnId: {}, PAN: {}", txnId, maskPan(request.getPan()));

        return riskEngine.assessRisk(request)
            .flatMap(assessment -> {
                // Build response
                ValidateResponse response = ValidateResponse.builder()
                    .txnId(txnId)
                    .status(assessment.getStatus())
                    .riskScore(assessment.getRiskScore())
                    .reasons(assessment.getReasons())
                    .requiredDocs(assessment.getRequiredDocs())
                    .rbiRef(assessment.getRbiRef())
                    .remainingLimit(assessment.getRemainingLimit())
                    .processingTimeMs(System.currentTimeMillis() - startTime)
                    .timestamp(Instant.now())
                    .clientTxnRef(request.getClientTxnRef())
                    .auditMetadata(buildAuditMetadata(assessment))
                    .build();

                // Update metrics
                if (assessment.getStatus() == ValidateResponse.ValidationStatus.BLOCK) {
                    validationBlockedTotal.increment();
                } else if (assessment.getStatus() == ValidateResponse.ValidationStatus.APPROVE) {
                    validationApprovedTotal.increment();
                }

                // Async operations: audit log, limit update, Kafka event
                return Mono.when(
                    saveAuditLog(request, response, clientIp, userAgent, assessment),
                    updateLimitTracker(request, assessment.getStatus()),
                    kafkaEventService.publishValidationEvent(response)
                ).thenReturn(response);
            })
            .doOnSuccess(response -> {
                validationTimer.record(java.time.Duration.ofMillis(response.getProcessingTimeMs()));
                log.info("Validation completed: txnId={}, status={}, riskScore={}, duration={}ms",
                    response.getTxnId(), response.getStatus(), response.getRiskScore(), response.getProcessingTimeMs());
            })
            .doOnError(error -> {
                log.error("Validation failed for PAN: {}", maskPan(request.getPan()), error);
                meterRegistry.counter("zorvyn_validation_errors_total").increment();
            });
    }

    public Mono<ValidateResponse> validateFallback(ValidateRequest request, String clientIp, String userAgent, Throwable t) {
        log.warn("Validation fallback triggered for PAN: {}, reason: {}", maskPan(request.getPan()), t.getMessage());
        
        return Mono.just(ValidateResponse.builder()
            .txnId(generateTxnId())
            .status(ValidateResponse.ValidationStatus.REVIEW)
            .riskScore(new BigDecimal("0.5"))
            .reasons(List.of("SERVICE_DEGRADED", "MANUAL_REVIEW_REQUIRED"))
            .requiredDocs(List.of("Manual_Review_Form"))
            .rbiRef("FALLBACK")
            .processingTimeMs(0L)
            .timestamp(Instant.now())
            .clientTxnRef(request.getClientTxnRef())
            .build());
    }

    @Timed(value = "validation.bulk", description = "Bulk transaction validation")
    @CircuitBreaker(name = "bulkValidationService", fallbackMethod = "bulkValidateFallback")
    public Mono<BulkValidateResponse> bulkValidate(BulkValidateRequest request, String clientIp, String userAgent) {
        long startTime = System.currentTimeMillis();
        String batchId = generateBatchId();

        log.info("Starting bulk validation: batchId={}, count={}", batchId, request.getTransactions().size());

        return Flux.fromIterable(request.getTransactions())
            .index()
            .flatMap(tuple -> {
                long index = tuple.getT1();
                ValidateRequest txn = tuple.getT2();
                
                return validate(txn, clientIp, userAgent)
                    .onErrorResume(error -> {
                        if (request.isContinueOnError()) {
                            log.warn("Bulk validation error at index {}, continuing: {}", index, error.getMessage());
                            return Mono.just(ValidateResponse.builder()
                                .txnId(generateTxnId())
                                .status(ValidateResponse.ValidationStatus.REVIEW)
                                .riskScore(BigDecimal.ZERO)
                                .reasons(List.of("PROCESSING_ERROR: " + error.getMessage()))
                                .timestamp(Instant.now())
                                .build());
                        }
                        return Mono.error(error);
                    });
            }, 10) // Parallel processing with concurrency of 10
            .collectList()
            .map(results -> {
                int approved = (int) results.stream()
                    .filter(r -> r.getStatus() == ValidateResponse.ValidationStatus.APPROVE)
                    .count();
                int blocked = (int) results.stream()
                    .filter(r -> r.getStatus() == ValidateResponse.ValidationStatus.BLOCK)
                    .count();
                int review = (int) results.stream()
                    .filter(r -> r.getStatus() == ValidateResponse.ValidationStatus.REVIEW)
                    .count();

                return BulkValidateResponse.builder()
                    .batchId(batchId)
                    .totalProcessed(results.size())
                    .approvedCount(approved)
                    .blockedCount(blocked)
                    .reviewCount(review)
                    .errorCount(0)
                    .results(results)
                    .batchReference(request.getBatchReference())
                    .totalProcessingTimeMs(System.currentTimeMillis() - startTime)
                    .timestamp(Instant.now())
                    .build();
            })
            .doOnSuccess(response -> 
                log.info("Bulk validation completed: batchId={}, total={}, approved={}, blocked={}, review={}, duration={}ms",
                    batchId, response.getTotalProcessed(), response.getApprovedCount(), 
                    response.getBlockedCount(), response.getReviewCount(), response.getTotalProcessingTimeMs()));
    }

    public Mono<BulkValidateResponse> bulkValidateFallback(BulkValidateRequest request, String clientIp, String userAgent, Throwable t) {
        log.warn("Bulk validation fallback triggered: {}", t.getMessage());
        
        return Mono.just(BulkValidateResponse.builder()
            .batchId(generateBatchId())
            .totalProcessed(0)
            .approvedCount(0)
            .blockedCount(0)
            .reviewCount(0)
            .errorCount(request.getTransactions().size())
            .batchReference(request.getBatchReference())
            .totalProcessingTimeMs(0L)
            .timestamp(Instant.now())
            .errors(List.of(BulkValidateResponse.BatchError.builder()
                .index(0)
                .errorCode("SERVICE_UNAVAILABLE")
                .errorMessage("Validation service temporarily unavailable: " + t.getMessage())
                .build()))
            .build());
    }

    public Mono<LimitResponse> getUserLimits(String pan) {
        String financialYear = getCurrentFinancialYear();

        return Mono.zip(
            limitTrackerRepository.findByPanAndFinancialYear(pan, financialYear)
                .defaultIfEmpty(LimitTracker.builder()
                    .pan(pan)
                    .annualRemitUsd(BigDecimal.ZERO)
                    .financialYear(financialYear)
                    .riskScore(BigDecimal.ZERO)
                    .build()),
            dynamicConfigService.getLrsAnnualLimit()
        ).map(tuple -> {
            LimitTracker tracker = tuple.getT1();
            BigDecimal lrsLimit = tuple.getT2();
            BigDecimal remaining = lrsLimit.subtract(tracker.getAnnualRemitUsd()).max(BigDecimal.ZERO);

            LocalDate[] fyDates = getFinancialYearDates();

            return LimitResponse.builder()
                .pan(pan)
                .lrsLimitUSD(lrsLimit)
                .annualRemitYTD(tracker.getAnnualRemitUsd())
                .remainingLimitUSD(remaining)
                .limitExceeded(remaining.compareTo(BigDecimal.ZERO) <= 0)
                .financialYear(financialYear)
                .fyStartDate(fyDates[0])
                .fyEndDate(fyDates[1])
                .lastUpdated(tracker.getLastUpdated())
                .riskScore(tracker.getRiskScore())
                .build();
        });
    }

    public Mono<OverrideResponse> override(OverrideRequest request, String adminId) {
        log.info("Processing override request for txnId: {} by admin: {}", request.getTxnId(), adminId);

        return auditLogRepository.findByTxnId(request.getTxnId())
            .switchIfEmpty(Mono.error(new IllegalArgumentException("Transaction not found: " + request.getTxnId())))
            .flatMap(auditLog -> {
                String previousStatus = auditLog.getDecision();
                Instant now = Instant.now();
                Instant expiresAt = request.getValidityHours() != null && request.getValidityHours() > 0 ?
                    now.plusSeconds(request.getValidityHours() * 3600L) : null;

                // Update audit log with override details
                AuditLog.OverrideInfo overrideInfo = AuditLog.OverrideInfo.builder()
                    .overrideId(generateOverrideId())
                    .previousDecision(previousStatus)
                    .newDecision(request.getNewStatus().name())
                    .reason(request.getReason())
                    .complianceOfficerId(request.getComplianceOfficerId() != null ? 
                        request.getComplianceOfficerId() : adminId)
                    .verifiedDocuments(request.getVerifiedDocuments())
                    .rbiExemptionRef(request.getRbiExemptionRef())
                    .timestamp(now)
                    .expiresAt(expiresAt)
                    .build();

                auditLog.setDecision(request.getNewStatus().name());
                auditLog.setOverrideDetails(overrideInfo);

                return auditLogRepository.save(auditLog)
                    .flatMap(savedAudit -> kafkaEventService.publishOverrideEvent(savedAudit, overrideInfo)
                        .thenReturn(OverrideResponse.builder()
                            .overrideId(overrideInfo.getOverrideId())
                            .txnId(request.getTxnId())
                            .previousStatus(ValidateResponse.ValidationStatus.valueOf(previousStatus))
                            .newStatus(request.getNewStatus())
                            .timestamp(now)
                            .expiresAt(expiresAt)
                            .success(true)
                            .message("Override applied successfully")
                            .auditRefId(savedAudit.getId())
                            .build()));
            })
            .doOnSuccess(response -> 
                log.info("Override successful: overrideId={}, txnId={}, {} -> {}", 
                    response.getOverrideId(), response.getTxnId(), 
                    response.getPreviousStatus(), response.getNewStatus()));
    }

    private ValidateResponse.AuditMetadata buildAuditMetadata(RiskEngine.RiskAssessment assessment) {
        List<ValidateResponse.RuleResult> ruleResults = assessment.getRuleEvaluations().stream()
            .map(eval -> ValidateResponse.RuleResult.builder()
                .ruleId(eval.getRuleId())
                .passed(eval.isPassed())
                .riskContribution(eval.getRiskContribution())
                .message(eval.getMessage())
                .build())
            .collect(Collectors.toList());

        return ValidateResponse.AuditMetadata.builder()
            .rulesEvaluated(ruleResults)
            .dataSources(List.of("Postgres", "Redis", "FATF_API"))
            .regulationVersion(assessment.getRegulationVersion())
            .build();
    }

    private Mono<AuditLog> saveAuditLog(
            ValidateRequest request, 
            ValidateResponse response,
            String clientIp,
            String userAgent,
            RiskEngine.RiskAssessment assessment) {
        
        List<AuditLog.RuleEvaluation> ruleEvals = assessment.getRuleEvaluations().stream()
            .map(eval -> AuditLog.RuleEvaluation.builder()
                .ruleId(eval.getRuleId())
                .ruleName(eval.getRuleName())
                .passed(eval.isPassed())
                .riskContribution(eval.getRiskContribution())
                .message(eval.getMessage())
                .build())
            .collect(Collectors.toList());

        AuditLog.SwiftDetails swiftDetails = null;
        if (request.getSwiftMT103() != null) {
            swiftDetails = AuditLog.SwiftDetails.builder()
                .sender(request.getSwiftMT103().getSender())
                .receiver(request.getSwiftMT103().getReceiver())
                .currency(request.getSwiftMT103().getCurrency())
                .orderingCustomerAccount(request.getSwiftMT103().getOrderingCustomerAccount())
                .beneficiaryAccount(request.getSwiftMT103().getBeneficiaryAccount())
                .build();
        }

        AuditLog auditLog = AuditLog.builder()
            .txnId(response.getTxnId())
            .pan(request.getPan())
            .zorvynClientId(request.getZorvynClientId())
            .decision(response.getStatus().name())
            .riskScore(response.getRiskScore())
            .amountUsd(request.getAmountUSD())
            .payeeCountry(request.getPayeeCountry())
            .purposeCode(request.getPurposeCode())
            .annualRemitYtd(request.getAnnualRemitYTD())
            .reasons(response.getReasons())
            .requiredDocs(response.getRequiredDocs())
            .rbiRef(response.getRbiRef())
            .rulesEvaluated(ruleEvals)
            .swiftDetails(swiftDetails)
            .clientIp(clientIp)
            .userAgent(userAgent)
            .processingTimeMs(response.getProcessingTimeMs())
            .timestamp(response.getTimestamp())
            .clientTxnRef(request.getClientTxnRef())
            .regulationVersion(assessment.getRegulationVersion())
            .build();

        return auditLogRepository.save(auditLog);
    }

    private Mono<Void> updateLimitTracker(ValidateRequest request, ValidateResponse.ValidationStatus status) {
        if (status != ValidateResponse.ValidationStatus.APPROVE) {
            return Mono.empty();
        }

        String financialYear = getCurrentFinancialYear();

        return limitTrackerRepository.findByPanAndFinancialYear(request.getPan(), financialYear)
            .switchIfEmpty(Mono.defer(() -> {
                LimitTracker newTracker = LimitTracker.builder()
                    .pan(request.getPan())
                    .annualRemitUsd(BigDecimal.ZERO)
                    .financialYear(financialYear)
                    .riskScore(BigDecimal.ZERO)
                    .createdAt(Instant.now())
                    .lastUpdated(Instant.now())
                    .zorvynClientId(request.getZorvynClientId())
                    .build();
                return limitTrackerRepository.save(newTracker);
            }))
            .flatMap(tracker -> {
                tracker.setAnnualRemitUsd(tracker.getAnnualRemitUsd().add(request.getAmountUSD()));
                tracker.setLastUpdated(Instant.now());
                return limitTrackerRepository.save(tracker);
            })
            .then();
    }

    private String generateTxnId() {
        return "TXN_" + java.time.LocalDate.now().toString().replace("-", "") + "_" + 
               UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private String generateBatchId() {
        return "BATCH_" + java.time.LocalDate.now().toString().replace("-", "") + "_" + 
               UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private String generateOverrideId() {
        return "OVR_" + java.time.LocalDate.now().toString().replace("-", "") + "_" + 
               UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private String getCurrentFinancialYear() {
        LocalDate today = LocalDate.now();
        int year = today.getYear();
        if (today.getMonth().compareTo(Month.APRIL) < 0) {
            year--;
        }
        return year + "-" + (year + 1);
    }

    private LocalDate[] getFinancialYearDates() {
        LocalDate today = LocalDate.now();
        int year = today.getYear();
        if (today.getMonth().compareTo(Month.APRIL) < 0) {
            year--;
        }
        return new LocalDate[] {
            LocalDate.of(year, Month.APRIL, 1),
            LocalDate.of(year + 1, Month.MARCH, 31)
        };
    }

    private String maskPan(String pan) {
        if (pan == null || pan.length() < 4) return "****";
        return pan.substring(0, 4) + "******";
    }
}
