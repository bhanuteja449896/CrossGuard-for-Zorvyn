package com.bhanu.zorvyn.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Response DTO for user limit information
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "User LRS limit information")
public class LimitResponse {

    @Schema(description = "PAN number", example = "ABCDE1234F")
    private String pan;

    @Schema(description = "Current LRS annual limit in USD", example = "250000")
    private BigDecimal lrsLimitUSD;

    @Schema(description = "Year-to-date remittance in USD", example = "280000")
    private BigDecimal annualRemitYTD;

    @Schema(description = "Remaining limit in USD", example = "0")
    private BigDecimal remainingLimitUSD;

    @Schema(description = "Whether limit is exceeded", example = "true")
    private boolean limitExceeded;

    @Schema(description = "Financial year", example = "2025-2026")
    private String financialYear;

    @Schema(description = "Financial year start date", example = "2025-04-01")
    private LocalDate fyStartDate;

    @Schema(description = "Financial year end date", example = "2026-03-31")
    private LocalDate fyEndDate;

    @Schema(description = "Last update timestamp")
    private Instant lastUpdated;

    @Schema(description = "Required documents pending")
    private List<String> pendingDocuments;

    @Schema(description = "User risk score", example = "0.85")
    private BigDecimal riskScore;

    @Schema(description = "Transaction history summary")
    private TransactionSummary transactionSummary;

    /**
     * Transaction summary for the user
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Transaction summary for the financial year")
    public static class TransactionSummary {
        @Schema(description = "Total transactions this FY", example = "25")
        private int totalTransactions;

        @Schema(description = "Approved transactions", example = "20")
        private int approvedCount;

        @Schema(description = "Blocked transactions", example = "5")
        private int blockedCount;

        @Schema(description = "Average transaction amount", example = "11200")
        private BigDecimal averageAmount;

        @Schema(description = "Top destination countries")
        private List<String> topCountries;
    }
}
