package com.bhanu.zorvyn.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request DTO for bulk cross-border payment validation
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Bulk cross-border payment validation request")
public class BulkValidateRequest {

    @NotEmpty(message = "At least one transaction is required")
    @Size(max = 100, message = "Maximum 100 transactions allowed per batch")
    @Valid
    @Schema(description = "List of transactions to validate (max 100)")
    private List<ValidateRequest> transactions;

    @Schema(description = "Continue processing on individual transaction failure", example = "true")
    private boolean continueOnError;

    @Schema(description = "Batch reference ID from client", example = "BATCH-2026-001")
    private String batchReference;

    @Schema(description = "Priority processing (requires premium plan)", example = "false")
    private boolean priorityProcessing;
}
