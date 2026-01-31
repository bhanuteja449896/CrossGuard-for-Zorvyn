package com.bhanu.zorvyn.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Response DTO for audit reports
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Audit report response")
public class AuditReportResponse {

    @Schema(description = "PAN number", example = "ABCDE1234F")
    private String pan;

    @Schema(description = "Report period start")
    private Instant periodStart;

    @Schema(description = "Report period end")
    private Instant periodEnd;

    @Schema(description = "Total transactions in period", example = "50")
    private int totalTransactions;

    @Schema(description = "Summary statistics")
    private ReportSummary summary;

    @Schema(description = "Transaction details")
    private List<TransactionAudit> transactions;

    @Schema(description = "Risk analysis")
    private RiskAnalysis riskAnalysis;

    @Schema(description = "Compliance summary")
    private ComplianceSummary compliance;

    /**
     * Report summary statistics
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Report summary statistics")
    public static class ReportSummary {
        @Schema(description = "Total amount in USD", example = "125000")
        private BigDecimal totalAmountUSD;

        @Schema(description = "Approved transactions", example = "40")
        private int approvedCount;

        @Schema(description = "Blocked transactions", example = "8")
        private int blockedCount;

        @Schema(description = "Review transactions", example = "2")
        private int reviewCount;

        @Schema(description = "Overridden transactions", example = "3")
        private int overriddenCount;

        @Schema(description = "Breakdown by country")
        private Map<String, CountryBreakdown> countryBreakdown;

        @Schema(description = "Breakdown by purpose code")
        private Map<String, BigDecimal> purposeCodeBreakdown;
    }

    /**
     * Country-wise breakdown
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Country-wise transaction breakdown")
    public static class CountryBreakdown {
        @Schema(description = "Transaction count", example = "15")
        private int count;

        @Schema(description = "Total amount in USD", example = "45000")
        private BigDecimal totalAmount;

        @Schema(description = "Country risk level", example = "HIGH")
        private String riskLevel;
    }

    /**
     * Individual transaction audit record
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Individual transaction audit record")
    public static class TransactionAudit {
        @Schema(description = "Transaction ID", example = "TXN_20260131_001")
        private String txnId;

        @Schema(description = "Transaction timestamp")
        private Instant timestamp;

        @Schema(description = "Amount in USD", example = "55000")
        private BigDecimal amountUSD;

        @Schema(description = "Destination country", example = "AE")
        private String country;

        @Schema(description = "Purpose code", example = "P0102")
        private String purposeCode;

        @Schema(description = "Validation status", example = "BLOCK")
        private ValidateResponse.ValidationStatus status;

        @Schema(description = "Risk score", example = "0.85")
        private BigDecimal riskScore;

        @Schema(description = "Block reasons if any")
        private List<String> reasons;

        @Schema(description = "Override details if overridden")
        private OverrideDetails override;

        @Schema(description = "Client IP address", example = "1.2.3.4")
        private String clientIp;
    }

    /**
     * Override details for a transaction
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Override details")
    public static class OverrideDetails {
        @Schema(description = "Override ID", example = "OVR_20260131_001")
        private String overrideId;

        @Schema(description = "Compliance officer ID", example = "CO_001")
        private String officerId;

        @Schema(description = "Override reason", example = "Documents verified manually")
        private String reason;

        @Schema(description = "Override timestamp")
        private Instant timestamp;
    }

    /**
     * Risk analysis for the period
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Risk analysis for the period")
    public static class RiskAnalysis {
        @Schema(description = "Average risk score", example = "0.45")
        private BigDecimal averageRiskScore;

        @Schema(description = "Maximum risk score", example = "0.95")
        private BigDecimal maxRiskScore;

        @Schema(description = "High risk transaction count", example = "8")
        private int highRiskCount;

        @Schema(description = "Risk trend (UP, DOWN, STABLE)", example = "UP")
        private String trend;

        @Schema(description = "Risk factors identified")
        private List<String> riskFactors;
    }

    /**
     * Compliance summary
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Compliance summary")
    public static class ComplianceSummary {
        @Schema(description = "LRS limit compliance", example = "true")
        private boolean lrsCompliant;

        @Schema(description = "All purpose codes valid", example = "true")
        private boolean purposeCodesValid;

        @Schema(description = "All required documents submitted", example = "false")
        private boolean documentsComplete;

        @Schema(description = "Pending documents")
        private List<String> pendingDocuments;

        @Schema(description = "Compliance issues")
        private List<String> issues;

        @Schema(description = "Recommendations")
        private List<String> recommendations;
    }
}
