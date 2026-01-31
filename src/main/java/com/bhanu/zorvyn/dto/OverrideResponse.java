package com.bhanu.zorvyn.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Response DTO for manual override operation
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Manual override response")
public class OverrideResponse {

    @Schema(description = "Override ID", example = "OVR_20260131_001")
    private String overrideId;

    @Schema(description = "Transaction ID that was overridden", example = "TXN_20260131_001")
    private String txnId;

    @Schema(description = "Previous status", example = "BLOCK")
    private ValidateResponse.ValidationStatus previousStatus;

    @Schema(description = "New status after override", example = "APPROVE")
    private ValidateResponse.ValidationStatus newStatus;

    @Schema(description = "Override timestamp")
    private Instant timestamp;

    @Schema(description = "Override validity expiry (null if permanent)")
    private Instant expiresAt;

    @Schema(description = "Success flag", example = "true")
    private boolean success;

    @Schema(description = "Additional message")
    private String message;

    @Schema(description = "Audit reference ID", example = "AUD_20260131_001")
    private String auditRefId;
}
