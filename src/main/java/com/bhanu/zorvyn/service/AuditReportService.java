package com.bhanu.zorvyn.service;

import com.bhanu.zorvyn.domain.AuditLog;
import com.bhanu.zorvyn.dto.AuditReportResponse;
import com.bhanu.zorvyn.dto.ValidateResponse;
import com.bhanu.zorvyn.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditReportService {

    private final AuditLogRepository auditLogRepository;
    private final DynamicConfigService dynamicConfigService;

    public Mono<AuditReportResponse> generateReport(String pan, Instant from, Instant to) {
        log.info("Generating audit report for PAN: {} from {} to {}", maskPan(pan), from, to);

        return auditLogRepository.findByPanAndTimestampBetweenOrderByTimestampDesc(pan, from, to)
            .collectList()
            .flatMap(logs -> buildAuditReport(pan, from, to, logs));
    }

    private Mono<AuditReportResponse> buildAuditReport(String pan, Instant from, Instant to, List<AuditLog> logs) {
        if (logs.isEmpty()) {
            return Mono.just(AuditReportResponse.builder()
                .pan(pan)
                .periodStart(from)
                .periodEnd(to)
                .totalTransactions(0)
                .build());
        }

        // Calculate summary statistics
        int approved = (int) logs.stream()
            .filter(l -> "APPROVE".equals(l.getDecision()))
            .count();
        int blocked = (int) logs.stream()
            .filter(l -> "BLOCK".equals(l.getDecision()))
            .count();
        int review = (int) logs.stream()
            .filter(l -> "REVIEW".equals(l.getDecision()))
            .count();
        int overridden = (int) logs.stream()
            .filter(l -> l.getOverrideDetails() != null)
            .count();

        BigDecimal totalAmount = logs.stream()
            .map(AuditLog::getAmountUsd)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Country breakdown
        Map<String, AuditReportResponse.CountryBreakdown> countryBreakdown = logs.stream()
            .collect(Collectors.groupingBy(
                AuditLog::getPayeeCountry,
                Collectors.collectingAndThen(
                    Collectors.toList(),
                    list -> AuditReportResponse.CountryBreakdown.builder()
                        .count(list.size())
                        .totalAmount(list.stream()
                            .map(AuditLog::getAmountUsd)
                            .reduce(BigDecimal.ZERO, BigDecimal::add))
                        .riskLevel(determineCountryRiskLevel(list))
                        .build()
                )
            ));

        // Purpose code breakdown
        Map<String, BigDecimal> purposeBreakdown = logs.stream()
            .collect(Collectors.groupingBy(
                AuditLog::getPurposeCode,
                Collectors.reducing(
                    BigDecimal.ZERO,
                    AuditLog::getAmountUsd,
                    BigDecimal::add
                )
            ));

        // Risk analysis
        BigDecimal avgRisk = logs.stream()
            .map(AuditLog::getRiskScore)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .divide(BigDecimal.valueOf(logs.size()), 2, RoundingMode.HALF_UP);

        BigDecimal maxRisk = logs.stream()
            .map(AuditLog::getRiskScore)
            .max(BigDecimal::compareTo)
            .orElse(BigDecimal.ZERO);

        int highRiskCount = (int) logs.stream()
            .filter(l -> l.getRiskScore().compareTo(new BigDecimal("0.7")) > 0)
            .count();

        // Transaction details
        List<AuditReportResponse.TransactionAudit> transactions = logs.stream()
            .map(this::mapToTransactionAudit)
            .collect(Collectors.toList());

        // Build response
        AuditReportResponse.ReportSummary summary = AuditReportResponse.ReportSummary.builder()
            .totalAmountUSD(totalAmount)
            .approvedCount(approved)
            .blockedCount(blocked)
            .reviewCount(review)
            .overriddenCount(overridden)
            .countryBreakdown(countryBreakdown)
            .purposeCodeBreakdown(purposeBreakdown)
            .build();

        AuditReportResponse.RiskAnalysis riskAnalysis = AuditReportResponse.RiskAnalysis.builder()
            .averageRiskScore(avgRisk)
            .maxRiskScore(maxRisk)
            .highRiskCount(highRiskCount)
            .trend(determineRiskTrend(logs))
            .riskFactors(identifyRiskFactors(logs))
            .build();

        return dynamicConfigService.getLrsAnnualLimit()
            .map(lrsLimit -> {
                AuditReportResponse.ComplianceSummary compliance = AuditReportResponse.ComplianceSummary.builder()
                    .lrsCompliant(totalAmount.compareTo(lrsLimit) <= 0)
                    .purposeCodesValid(logs.stream().noneMatch(l -> 
                        l.getReasons() != null && l.getReasons().contains("INVALID_PURPOSE_CODE")))
                    .documentsComplete(true) // Simplified
                    .pendingDocuments(List.of())
                    .issues(identifyComplianceIssues(logs))
                    .recommendations(generateRecommendations(logs, lrsLimit))
                    .build();

                return AuditReportResponse.builder()
                    .pan(pan)
                    .periodStart(from)
                    .periodEnd(to)
                    .totalTransactions(logs.size())
                    .summary(summary)
                    .transactions(transactions)
                    .riskAnalysis(riskAnalysis)
                    .compliance(compliance)
                    .build();
            });
    }

    private AuditReportResponse.TransactionAudit mapToTransactionAudit(AuditLog log) {
        AuditReportResponse.OverrideDetails overrideDetails = null;
        if (log.getOverrideDetails() != null) {
            overrideDetails = AuditReportResponse.OverrideDetails.builder()
                .overrideId(log.getOverrideDetails().getOverrideId())
                .officerId(log.getOverrideDetails().getComplianceOfficerId())
                .reason(log.getOverrideDetails().getReason())
                .timestamp(log.getOverrideDetails().getTimestamp())
                .build();
        }

        return AuditReportResponse.TransactionAudit.builder()
            .txnId(log.getTxnId())
            .timestamp(log.getTimestamp())
            .amountUSD(log.getAmountUsd())
            .country(log.getPayeeCountry())
            .purposeCode(log.getPurposeCode())
            .status(ValidateResponse.ValidationStatus.valueOf(log.getDecision()))
            .riskScore(log.getRiskScore())
            .reasons(log.getReasons())
            .override(overrideDetails)
            .clientIp(log.getClientIp())
            .build();
    }

    private String determineCountryRiskLevel(List<AuditLog> logs) {
        long blockedCount = logs.stream().filter(l -> "BLOCK".equals(l.getDecision())).count();
        double blockRate = (double) blockedCount / logs.size();
        
        if (blockRate > 0.5) return "HIGH";
        if (blockRate > 0.2) return "MEDIUM";
        return "LOW";
    }

    private String determineRiskTrend(List<AuditLog> logs) {
        if (logs.size() < 5) return "INSUFFICIENT_DATA";
        
        // Compare average risk score of first half vs second half
        int midPoint = logs.size() / 2;
        BigDecimal firstHalfAvg = logs.subList(midPoint, logs.size()).stream()
            .map(AuditLog::getRiskScore)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .divide(BigDecimal.valueOf(logs.size() - midPoint), 2, RoundingMode.HALF_UP);
        
        BigDecimal secondHalfAvg = logs.subList(0, midPoint).stream()
            .map(AuditLog::getRiskScore)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .divide(BigDecimal.valueOf(midPoint), 2, RoundingMode.HALF_UP);
        
        int comparison = secondHalfAvg.compareTo(firstHalfAvg);
        if (comparison > 0) return "UP";
        if (comparison < 0) return "DOWN";
        return "STABLE";
    }

    private List<String> identifyRiskFactors(List<AuditLog> logs) {
        Map<String, Integer> factorCount = new HashMap<>();
        
        logs.stream()
            .filter(l -> l.getReasons() != null)
            .flatMap(l -> l.getReasons().stream())
            .forEach(reason -> factorCount.merge(reason, 1, Integer::sum));
        
        return factorCount.entrySet().stream()
            .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
            .limit(5)
            .map(Map.Entry::getKey)
            .collect(Collectors.toList());
    }

    private List<String> identifyComplianceIssues(List<AuditLog> logs) {
        List<String> issues = new java.util.ArrayList<>();
        
        long blockedCount = logs.stream().filter(l -> "BLOCK".equals(l.getDecision())).count();
        if (blockedCount > logs.size() * 0.3) {
            issues.add("High block rate (>" + ((blockedCount * 100) / logs.size()) + "%)");
        }
        
        boolean hasLrsViolation = logs.stream()
            .anyMatch(l -> l.getReasons() != null && l.getReasons().contains("EXCEEDS_LRS_LIMIT"));
        if (hasLrsViolation) {
            issues.add("LRS limit violations detected");
        }
        
        boolean hasHighRiskCountry = logs.stream()
            .anyMatch(l -> l.getReasons() != null && l.getReasons().contains("HIGH_RISK_COUNTRY"));
        if (hasHighRiskCountry) {
            issues.add("Transactions to FATF grey/black list countries");
        }
        
        return issues;
    }

    private List<String> generateRecommendations(List<AuditLog> logs, BigDecimal lrsLimit) {
        List<String> recommendations = new java.util.ArrayList<>();
        
        BigDecimal totalAmount = logs.stream()
            .map(AuditLog::getAmountUsd)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        if (totalAmount.compareTo(lrsLimit.multiply(new BigDecimal("0.8"))) > 0) {
            recommendations.add("Approaching LRS limit - consider planning for next financial year");
        }
        
        long highRiskCountryCount = logs.stream()
            .filter(l -> l.getReasons() != null && l.getReasons().contains("HIGH_RISK_COUNTRY"))
            .count();
        if (highRiskCountryCount > 3) {
            recommendations.add("Multiple transactions to high-risk countries - ensure enhanced due diligence");
        }
        
        long overriddenCount = logs.stream()
            .filter(l -> l.getOverrideDetails() != null)
            .count();
        if (overriddenCount > logs.size() * 0.1) {
            recommendations.add("High override rate - review initial transaction patterns");
        }
        
        return recommendations;
    }

    private String maskPan(String pan) {
        if (pan == null || pan.length() < 4) return "****";
        return pan.substring(0, 4) + "******";
    }
}
