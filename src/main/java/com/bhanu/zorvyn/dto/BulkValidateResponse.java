package com.bhanu.zorvyn.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Response DTO for bulk cross-border payment validation
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Bulk cross-border payment validation response")
public class BulkValidateResponse {

    @Schema(description = "Unique batch ID", example = "BATCH_20260131_001")
    private String batchId;

    @Schema(description = "Total transactions processed", example = "50")
    private int totalProcessed;

    @Schema(description = "Approved transaction count", example = "35")
    private int approvedCount;

    @Schema(description = "Blocked transaction count", example = "10")
    private int blockedCount;

    @Schema(description = "Review required count", example = "5")
    private int reviewCount;

    @Schema(description = "Failed/Error count", example = "0")
    private int errorCount;

    @Schema(description = "Individual transaction results")
    private List<ValidateResponse> results;

    @Schema(description = "Batch reference echoed back")
    private String batchReference;

    @Schema(description = "Total processing time in milliseconds", example = "1250")
    private Long totalProcessingTimeMs;

    @Schema(description = "Batch processing timestamp")
    private Instant timestamp;

    @Schema(description = "Error details if any")
    private List<BatchError> errors;

    /**
     * Batch processing error details
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Batch processing error details")
    public static class BatchError {
        @Schema(description = "Index in the batch", example = "5")
        private int index;

        @Schema(description = "PAN of failed transaction", example = "ABCDE1234F")
        private String pan;

        @Schema(description = "Error code", example = "VALIDATION_ERROR")
        private String errorCode;

        @Schema(description = "Error message", example = "Invalid PAN format")
        private String errorMessage;
    }
}
