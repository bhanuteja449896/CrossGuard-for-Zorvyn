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

/**
 * Response DTO for cross-border payment validation
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Cross-border payment validation response")
public class ValidateResponse {

    @Schema(description = "Unique transaction ID", example = "TXN_20260131_001")
    private String txnId;

    @Schema(description = "Validation status", example = "BLOCK", allowableValues = {"APPROVE", "BLOCK", "REVIEW"})
    private ValidationStatus status;

    @Schema(description = "Risk score (0.0 to 1.0)", example = "0.85")
    private BigDecimal riskScore;

    @Schema(description = "Reasons for the decision")
    private List<String> reasons;

    @Schema(description = "Required documents for compliance")
    private List<String> requiredDocs;

    @Schema(description = "RBI reference for the rule applied", example = "LRS_250K_2026")
    private String rbiRef;

    @Schema(description = "Remaining LRS limit for the financial year", example = "0")
    private BigDecimal remainingLimit;

    @Schema(description = "Processing time in milliseconds", example = "45")
    private Long processingTimeMs;

    @Schema(description = "Timestamp of validation", example = "2026-01-31T22:44:00Z")
    private Instant timestamp;

    @Schema(description = "Client transaction reference echoed back")
    private String clientTxnRef;

    @Schema(description = "Additional metadata for audit")
    private AuditMetadata auditMetadata;

    /**
     * Validation status enum
     */
    public enum ValidationStatus {
        APPROVE,
        BLOCK,
        REVIEW
    }

    /**
     * Audit metadata for compliance tracking
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Audit metadata for compliance tracking")
    public static class AuditMetadata {
        @Schema(description = "Rules evaluated")
        private List<RuleResult> rulesEvaluated;

        @Schema(description = "Data sources consulted")
        private List<String> dataSources;

        @Schema(description = "Regulation version applied", example = "FEMA_2026_v2.1")
        private String regulationVersion;
    }

    /**
     * Individual rule evaluation result
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Individual rule evaluation result")
    public static class RuleResult {
        @Schema(description = "Rule identifier", example = "LRS_LIMIT_CHECK")
        private String ruleId;

        @Schema(description = "Rule passed or failed", example = "false")
        private boolean passed;

        @Schema(description = "Risk contribution from this rule", example = "0.4")
        private BigDecimal riskContribution;

        @Schema(description = "Rule description", example = "LRS annual limit exceeded")
        private String message;
    }
}
