package com.bhanu.zorvyn.controller;

import com.bhanu.zorvyn.dto.*;
import com.bhanu.zorvyn.service.AuditReportService;
import com.bhanu.zorvyn.service.ValidationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Validation", description = "Cross-border payment validation APIs")
@SecurityRequirement(name = "bearerAuth")
public class ValidationController {

    private final ValidationService validationService;
    private final AuditReportService auditReportService;

    @PostMapping(value = "/validate", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
        summary = "Validate single transaction",
        description = "Validates a cross-border payment against FEMA/RBI compliance rules. " +
                      "Returns decision (APPROVE/BLOCK/REVIEW), risk score, and required documents."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Validation completed",
            content = @Content(schema = @Schema(implementation = ValidateResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid request"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "429", description = "Rate limit exceeded"),
        @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public Mono<ValidateResponse> validateTransaction(
            @Valid @RequestBody ValidateRequest request,
            ServerHttpRequest httpRequest) {
        
        String clientIp = extractClientIp(httpRequest);
        String userAgent = httpRequest.getHeaders().getFirst("User-Agent");
        
        log.info("Validation request received from IP: {}", clientIp);
        
        return validationService.validate(request, clientIp, userAgent);
    }

    @PostMapping(value = "/bulk-validate", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
        summary = "Bulk validate transactions",
        description = "Validates multiple cross-border payments in a single batch (max 100). " +
                      "Returns individual results for each transaction."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Bulk validation completed",
            content = @Content(schema = @Schema(implementation = BulkValidateResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid request or too many transactions"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "429", description = "Rate limit exceeded"),
        @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public Mono<BulkValidateResponse> bulkValidateTransactions(
            @Valid @RequestBody BulkValidateRequest request,
            ServerHttpRequest httpRequest) {
        
        String clientIp = extractClientIp(httpRequest);
        String userAgent = httpRequest.getHeaders().getFirst("User-Agent");
        
        log.info("Bulk validation request received: {} transactions from IP: {}", 
            request.getTransactions().size(), clientIp);
        
        return validationService.bulkValidate(request, clientIp, userAgent);
    }

    /**
     * Get user limits information
     */
    @GetMapping(value = "/limits/{pan}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
        summary = "Get user limits",
        description = "Returns the current LRS limit status, YTD remittance, and remaining limit for a PAN."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Limit information retrieved",
            content = @Content(schema = @Schema(implementation = LimitResponse.class))),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "PAN not found")
    })
    public Mono<LimitResponse> getUserLimits(
            @Parameter(description = "Indian PAN number", example = "ABCDE1234F")
            @PathVariable String pan) {
        
        log.info("Fetching limits for PAN: {}", maskPan(pan));
        return validationService.getUserLimits(pan.toUpperCase());
    }

    /**
     * Get audit reports for a PAN
     */
    @GetMapping(value = "/reports/{pan}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
        summary = "Get audit reports",
        description = "Generates a comprehensive audit report for a PAN within the specified date range."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Report generated",
            content = @Content(schema = @Schema(implementation = AuditReportResponse.class))),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "PAN not found")
    })
    public Mono<AuditReportResponse> getAuditReports(
            @Parameter(description = "Indian PAN number", example = "ABCDE1234F")
            @PathVariable String pan,
            @Parameter(description = "Report start date (YYYY-MM-DD)", example = "2026-01-01")
            @RequestParam(required = false) String from,
            @Parameter(description = "Report end date (YYYY-MM-DD)", example = "2026-01-31")
            @RequestParam(required = false) String to) {
        
        Instant fromInstant = from != null ? 
            LocalDate.parse(from).atStartOfDay().toInstant(ZoneOffset.UTC) :
            LocalDate.now().minusMonths(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        
        Instant toInstant = to != null ?
            LocalDate.parse(to).plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC) :
            Instant.now();
        
        log.info("Generating audit report for PAN: {} from {} to {}", 
            maskPan(pan), fromInstant, toInstant);
        
        return auditReportService.generateReport(pan.toUpperCase(), fromInstant, toInstant);
    }

    /**
     * Manual override of validation decision (Admin only)
     */
    @PostMapping(value = "/override", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    @Operation(
        summary = "Manual override",
        description = "Allows compliance officers to manually override a validation decision. " +
                      "Requires ADMIN role."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Override applied",
            content = @Content(schema = @Schema(implementation = OverrideResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid request"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "403", description = "Forbidden - Admin only"),
        @ApiResponse(responseCode = "404", description = "Transaction not found")
    })
    public Mono<OverrideResponse> overrideDecision(
            @Valid @RequestBody OverrideRequest request,
            @RequestHeader(value = "X-Admin-Id", required = false) String adminId) {
        
        log.info("Override request for txnId: {} by admin: {}", request.getTxnId(), adminId);
        return validationService.override(request, adminId != null ? adminId : "SYSTEM");
    }

    // ==================== HELPER METHODS ====================

    private String extractClientIp(ServerHttpRequest request) {
        String xForwardedFor = request.getHeaders().getFirst("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        String xRealIp = request.getHeaders().getFirst("X-Real-IP");
        if (xRealIp != null && !xRealIp.isEmpty()) {
            return xRealIp;
        }
        if (request.getRemoteAddress() != null) {
            return request.getRemoteAddress().getAddress().getHostAddress();
        }
        return "unknown";
    }

    private String maskPan(String pan) {
        if (pan == null || pan.length() < 4) return "****";
        return pan.substring(0, 4) + "******";
    }
}
