package com.bhanu.zorvyn.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request DTO for cross-border payment validation
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Cross-border payment validation request")
public class ValidateRequest {

    @NotBlank(message = "PAN is required")
    @Pattern(regexp = "^[A-Z]{5}[0-9]{4}[A-Z]{1}$", message = "Invalid PAN format")
    @Schema(description = "Indian PAN number", example = "ABCDE1234F", required = true)
    private String pan;

    @NotBlank(message = "Payee country is required")
    @Size(min = 2, max = 2, message = "Country code must be 2 characters (ISO 3166-1 alpha-2)")
    @Schema(description = "Payee country code (ISO 3166-1 alpha-2)", example = "AE", required = true)
    private String payeeCountry;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    @DecimalMax(value = "10000000", message = "Amount exceeds maximum limit")
    @Schema(description = "Transaction amount in USD", example = "55000", required = true)
    private BigDecimal amountUSD;

    @NotBlank(message = "Purpose code is required")
    @Pattern(regexp = "^[A-Z][0-9]{4}$", message = "Invalid purpose code format")
    @Schema(description = "RBI purpose code", example = "P0102", required = true)
    private String purposeCode;

    @NotNull(message = "Annual remit YTD is required")
    @DecimalMin(value = "0", message = "Annual remit YTD cannot be negative")
    @Schema(description = "Year-to-date remittance amount in USD", example = "280000", required = true)
    private BigDecimal annualRemitYTD;

    @Valid
    @Schema(description = "SWIFT MT103 message details")
    private SwiftMT103 swiftMT103;

    @Schema(description = "Zorvyn client ID for multi-tenancy", example = "ZORVYN_CLIENT_001")
    private String zorvynClientId;

    @Schema(description = "Optional transaction reference from client", example = "INV-2026-001")
    private String clientTxnRef;

    /**
     * SWIFT MT103 message details
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "SWIFT MT103 message details")
    public static class SwiftMT103 {

        @NotBlank(message = "Sender BIC is required")
        @Pattern(regexp = "^[A-Z]{6}[A-Z0-9]{2}([A-Z0-9]{3})?$", message = "Invalid sender BIC format")
        @Schema(description = "Sender bank BIC code", example = "ICICIINBB123", required = true)
        private String sender;

        @NotBlank(message = "Receiver BIC is required")
        @Pattern(regexp = "^[A-Z]{6}[A-Z0-9]{2}([A-Z0-9]{3})?$", message = "Invalid receiver BIC format")
        @Schema(description = "Receiver bank BIC code", example = "HSBCUS33XXX", required = true)
        private String receiver;

        @NotBlank(message = "Currency is required")
        @Size(min = 3, max = 3, message = "Currency code must be 3 characters")
        @Schema(description = "Transaction currency (ISO 4217)", example = "USD", required = true)
        private String currency;

        @Schema(description = "Ordering customer account", example = "1234567890")
        private String orderingCustomerAccount;

        @Schema(description = "Beneficiary customer account", example = "9876543210")
        private String beneficiaryAccount;

        @Schema(description = "Remittance information", example = "Payment for services")
        private String remittanceInfo;
    }
}
