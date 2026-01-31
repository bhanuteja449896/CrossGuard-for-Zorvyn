package com.bhanu.zorvyn.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request DTO for manual override of validation decision
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Manual override request for compliance officers")
public class OverrideRequest {

    @NotBlank(message = "Transaction ID is required")
    @Schema(description = "Transaction ID to override", example = "TXN_20260131_001", required = true)
    private String txnId;

    @NotNull(message = "New status is required")
    @Schema(description = "New validation status", example = "APPROVE", required = true)
    private ValidateResponse.ValidationStatus newStatus;

    @NotBlank(message = "Override reason is required")
    @Schema(description = "Reason for override", example = "Manual verification completed, documents verified", required = true)
    private String reason;

    @Schema(description = "Documents verified for override")
    private List<String> verifiedDocuments;

    @Schema(description = "RBI exemption reference if applicable", example = "RBI/2025-26/EXM/001")
    private String rbiExemptionRef;

    @Schema(description = "Compliance officer ID", example = "CO_001")
    private String complianceOfficerId;

    @Schema(description = "Additional notes for audit trail")
    private String auditNotes;

    @Schema(description = "Override validity in hours (0 for permanent)", example = "24")
    private Integer validityHours;
}
