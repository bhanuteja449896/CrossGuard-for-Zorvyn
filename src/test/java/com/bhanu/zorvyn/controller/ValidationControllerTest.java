package com.bhanu.zorvyn.controller;

import com.bhanu.zorvyn.dto.*;
import com.bhanu.zorvyn.service.AuditReportService;
import com.bhanu.zorvyn.service.ValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@WebFluxTest(ValidationController.class)
@Import(TestSecurityConfig.class)
class ValidationControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private ValidationService validationService;

    @MockBean
    private AuditReportService auditReportService;

    @Test
    @DisplayName("POST /api/v1/validate - Should validate transaction successfully")
    @WithMockUser(roles = "USER")
    void shouldValidateTransaction() {
        // Given
        ValidateRequest request = createValidRequest();
        ValidateResponse response = createApprovedResponse();

        when(validationService.validate(any(ValidateRequest.class)))
                .thenReturn(Mono.just(response));

        // When & Then
        webTestClient.post()
                .uri("/api/v1/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("APPROVED")
                .jsonPath("$.transactionId").exists()
                .jsonPath("$.riskScore").exists();

        verify(validationService, times(1)).validate(any(ValidateRequest.class));
    }

    @Test
    @DisplayName("POST /api/v1/validate - Should return blocked for LRS violation")
    @WithMockUser(roles = "USER")
    void shouldReturnBlockedForLrsViolation() {
        // Given
        ValidateRequest request = createValidRequest();
        request.setAmountUsd(BigDecimal.valueOf(300000));
        ValidateResponse response = createBlockedResponse();

        when(validationService.validate(any(ValidateRequest.class)))
                .thenReturn(Mono.just(response));

        // When & Then
        webTestClient.post()
                .uri("/api/v1/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("BLOCKED")
                .jsonPath("$.violations").isArray();
    }

    @Test
    @DisplayName("POST /api/v1/bulk-validate - Should handle bulk validation")
    @WithMockUser(roles = "USER")
    void shouldHandleBulkValidation() {
        // Given
        BulkValidateRequest request = new BulkValidateRequest();
        request.setTransactions(List.of(createValidRequest(), createValidRequest()));
        
        BulkValidateResponse response = new BulkValidateResponse();
        response.setTotalTransactions(2);
        response.setApproved(2);
        response.setBlocked(0);
        response.setFlagged(0);
        response.setResults(List.of(createApprovedResponse(), createApprovedResponse()));

        when(validationService.bulkValidate(any(BulkValidateRequest.class)))
                .thenReturn(Mono.just(response));

        // When & Then
        webTestClient.post()
                .uri("/api/v1/bulk-validate")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalTransactions").isEqualTo(2)
                .jsonPath("$.approved").isEqualTo(2);
    }

    @Test
    @DisplayName("GET /api/v1/limits/{pan} - Should return user limits")
    @WithMockUser(roles = "USER")
    void shouldReturnUserLimits() {
        // Given
        String pan = "ABCDE1234F";
        LimitResponse response = new LimitResponse();
        response.setPan(pan);
        response.setFinancialYear("2024-25");
        response.setAnnualLimit(BigDecimal.valueOf(250000));
        response.setUtilized(BigDecimal.valueOf(50000));
        response.setAvailable(BigDecimal.valueOf(200000));

        when(validationService.getUserLimits(pan)).thenReturn(Mono.just(response));

        // When & Then
        webTestClient.get()
                .uri("/api/v1/limits/{pan}", pan)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.pan").isEqualTo(pan)
                .jsonPath("$.available").isEqualTo(200000);
    }

    @Test
    @DisplayName("POST /api/v1/validate - Should return 400 for invalid PAN")
    @WithMockUser(roles = "USER")
    void shouldReturn400ForInvalidPan() {
        // Given
        ValidateRequest request = createValidRequest();
        request.setPan("INVALID");

        // When & Then
        webTestClient.post()
                .uri("/api/v1/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    @DisplayName("POST /api/v1/validate - Should return 401 for unauthenticated request")
    void shouldReturn401ForUnauthenticatedRequest() {
        // Given
        ValidateRequest request = createValidRequest();

        // When & Then
        webTestClient.post()
                .uri("/api/v1/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isUnauthorized();
    }

    private ValidateRequest createValidRequest() {
        ValidateRequest request = new ValidateRequest();
        request.setPan("ABCDE1234F");
        request.setAmountUsd(BigDecimal.valueOf(10000));
        request.setDestinationCountry("US");
        request.setPurposeCode("P0001");
        request.setBeneficiaryName("John Doe");
        request.setBeneficiaryAccount("1234567890");
        request.setBeneficiaryBank("CITIUS33");
        request.setClientId("ZORVYN001");
        return request;
    }

    private ValidateResponse createApprovedResponse() {
        ValidateResponse response = new ValidateResponse();
        response.setTransactionId(UUID.randomUUID().toString());
        response.setStatus("APPROVED");
        response.setRiskScore(BigDecimal.valueOf(0.15));
        response.setLrsUtilized(BigDecimal.valueOf(60000));
        response.setLrsRemaining(BigDecimal.valueOf(190000));
        response.setTimestamp(Instant.now());
        response.setRulesApplied(List.of("LRS_CHECK", "FATF_CHECK", "PURPOSE_CODE_CHECK"));
        return response;
    }

    private ValidateResponse createBlockedResponse() {
        ValidateResponse response = new ValidateResponse();
        response.setTransactionId(UUID.randomUUID().toString());
        response.setStatus("BLOCKED");
        response.setRiskScore(BigDecimal.valueOf(0.9));
        response.setViolations(List.of("LRS_LIMIT_EXCEEDED"));
        response.setTimestamp(Instant.now());
        return response;
    }
}
