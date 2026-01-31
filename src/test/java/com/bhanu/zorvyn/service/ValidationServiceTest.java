package com.bhanu.zorvyn.service;

import com.bhanu.zorvyn.domain.*;
import com.bhanu.zorvyn.dto.ValidateRequest;
import com.bhanu.zorvyn.dto.ValidateResponse;
import com.bhanu.zorvyn.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ValidationServiceTest {

    @Mock
    private DynamicConfigService configService;

    @Mock
    private RiskEngine riskEngine;

    @Mock
    private KafkaEventService kafkaEventService;

    @Mock
    private LimitTrackerRepository limitTrackerRepository;

    @Mock
    private AuditLogRepository auditLogRepository;

    @Mock
    private CountryRiskRepository countryRiskRepository;

    private ValidationService validationService;

    @BeforeEach
    void setUp() {
        validationService = new ValidationService(
                configService,
                riskEngine,
                kafkaEventService,
                limitTrackerRepository,
                auditLogRepository,
                countryRiskRepository
        );
    }

    @Test
    @DisplayName("Should approve transaction under LRS limit with low-risk country")
    void shouldApproveValidTransaction() {
        // Given
        ValidateRequest request = createValidRequest();
        LimitTracker tracker = createLimitTracker(50000.0);
        CountryRisk countryRisk = createLowRiskCountry();
        RiskEngine.RiskResult riskResult = new RiskEngine.RiskResult(
                BigDecimal.valueOf(0.15), false, false, java.util.List.of());

        when(configService.getLrsAnnualLimit()).thenReturn(Mono.just(BigDecimal.valueOf(250000)));
        when(configService.isValidPurposeCode(anyString())).thenReturn(Mono.just(true));
        when(limitTrackerRepository.findByPanAndFinancialYear(anyString(), anyString()))
                .thenReturn(Mono.just(tracker));
        when(countryRiskRepository.findByCountryCodeAndIsActiveTrue(anyString()))
                .thenReturn(Mono.just(countryRisk));
        when(riskEngine.evaluateRisk(any())).thenReturn(Mono.just(riskResult));
        when(limitTrackerRepository.save(any())).thenReturn(Mono.just(tracker));
        when(auditLogRepository.save(any())).thenReturn(Mono.just(new AuditLog()));
        when(kafkaEventService.publishValidationEvent(any())).thenReturn(Mono.empty());

        // When & Then
        StepVerifier.create(validationService.validate(request))
                .expectNextMatches(response ->
                        "APPROVED".equals(response.getStatus()) &&
                        response.getRiskScore().compareTo(BigDecimal.valueOf(0.7)) < 0)
                .verifyComplete();
    }

    @Test
    @DisplayName("Should block transaction exceeding LRS limit")
    void shouldBlockTransactionExceedingLrsLimit() {
        // Given
        ValidateRequest request = createValidRequest();
        request.setAmountUsd(BigDecimal.valueOf(200000));
        LimitTracker tracker = createLimitTracker(100000.0);
        CountryRisk countryRisk = createLowRiskCountry();
        RiskEngine.RiskResult riskResult = new RiskEngine.RiskResult(
                BigDecimal.valueOf(0.85), true, false, java.util.List.of("LRS_LIMIT_EXCEEDED"));

        when(configService.getLrsAnnualLimit()).thenReturn(Mono.just(BigDecimal.valueOf(250000)));
        when(configService.isValidPurposeCode(anyString())).thenReturn(Mono.just(true));
        when(limitTrackerRepository.findByPanAndFinancialYear(anyString(), anyString()))
                .thenReturn(Mono.just(tracker));
        when(countryRiskRepository.findByCountryCodeAndIsActiveTrue(anyString()))
                .thenReturn(Mono.just(countryRisk));
        when(riskEngine.evaluateRisk(any())).thenReturn(Mono.just(riskResult));
        when(auditLogRepository.save(any())).thenReturn(Mono.just(new AuditLog()));
        when(kafkaEventService.publishAlert(any())).thenReturn(Mono.empty());

        // When & Then
        StepVerifier.create(validationService.validate(request))
                .expectNextMatches(response ->
                        "BLOCKED".equals(response.getStatus()) &&
                        response.getViolations().contains("LRS_LIMIT_EXCEEDED"))
                .verifyComplete();
    }

    @Test
    @DisplayName("Should flag transaction to FATF grey list country")
    void shouldFlagTransactionToGreyListCountry() {
        // Given
        ValidateRequest request = createValidRequest();
        request.setDestinationCountry("AE");
        LimitTracker tracker = createLimitTracker(50000.0);
        CountryRisk countryRisk = createGreyListCountry();
        RiskEngine.RiskResult riskResult = new RiskEngine.RiskResult(
                BigDecimal.valueOf(0.65), false, true, java.util.List.of("FATF_GREY_LIST"));

        when(configService.getLrsAnnualLimit()).thenReturn(Mono.just(BigDecimal.valueOf(250000)));
        when(configService.isValidPurposeCode(anyString())).thenReturn(Mono.just(true));
        when(limitTrackerRepository.findByPanAndFinancialYear(anyString(), anyString()))
                .thenReturn(Mono.just(tracker));
        when(countryRiskRepository.findByCountryCodeAndIsActiveTrue(anyString()))
                .thenReturn(Mono.just(countryRisk));
        when(riskEngine.evaluateRisk(any())).thenReturn(Mono.just(riskResult));
        when(limitTrackerRepository.save(any())).thenReturn(Mono.just(tracker));
        when(auditLogRepository.save(any())).thenReturn(Mono.just(new AuditLog()));
        when(kafkaEventService.publishValidationEvent(any())).thenReturn(Mono.empty());

        // When & Then
        StepVerifier.create(validationService.validate(request))
                .expectNextMatches(response ->
                        "FLAGGED".equals(response.getStatus()) &&
                        response.getRequiredDocuments() != null)
                .verifyComplete();
    }

    @Test
    @DisplayName("Should block transaction to sanctioned country")
    void shouldBlockTransactionToSanctionedCountry() {
        // Given
        ValidateRequest request = createValidRequest();
        request.setDestinationCountry("IR");
        LimitTracker tracker = createLimitTracker(50000.0);
        CountryRisk countryRisk = createSanctionedCountry();
        RiskEngine.RiskResult riskResult = new RiskEngine.RiskResult(
                BigDecimal.valueOf(1.0), true, false, java.util.List.of("SANCTIONED_COUNTRY"));

        when(configService.getLrsAnnualLimit()).thenReturn(Mono.just(BigDecimal.valueOf(250000)));
        when(configService.isValidPurposeCode(anyString())).thenReturn(Mono.just(true));
        when(limitTrackerRepository.findByPanAndFinancialYear(anyString(), anyString()))
                .thenReturn(Mono.just(tracker));
        when(countryRiskRepository.findByCountryCodeAndIsActiveTrue(anyString()))
                .thenReturn(Mono.just(countryRisk));
        when(riskEngine.evaluateRisk(any())).thenReturn(Mono.just(riskResult));
        when(auditLogRepository.save(any())).thenReturn(Mono.just(new AuditLog()));
        when(kafkaEventService.publishAlert(any())).thenReturn(Mono.empty());

        // When & Then
        StepVerifier.create(validationService.validate(request))
                .expectNextMatches(response ->
                        "BLOCKED".equals(response.getStatus()) &&
                        response.getViolations().contains("SANCTIONED_COUNTRY"))
                .verifyComplete();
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

    private LimitTracker createLimitTracker(double usedAmount) {
        LimitTracker tracker = new LimitTracker();
        tracker.setId(1L);
        tracker.setPan("ABCDE1234F");
        tracker.setAnnualRemitUsd(BigDecimal.valueOf(usedAmount));
        tracker.setFinancialYear("2024-25");
        tracker.setLastUpdated(Instant.now());
        return tracker;
    }

    private CountryRisk createLowRiskCountry() {
        CountryRisk country = new CountryRisk();
        country.setCountryCode("US");
        country.setCountryName("United States");
        country.setFatfStatus("WHITE");
        country.setRiskScore(BigDecimal.valueOf(0.1));
        country.setIsSanctioned(false);
        country.setIsActive(true);
        return country;
    }

    private CountryRisk createGreyListCountry() {
        CountryRisk country = new CountryRisk();
        country.setCountryCode("AE");
        country.setCountryName("United Arab Emirates");
        country.setFatfStatus("GREY");
        country.setRiskScore(BigDecimal.valueOf(0.65));
        country.setIsSanctioned(false);
        country.setRequiresEnhancedDueDiligence(true);
        country.setIsActive(true);
        return country;
    }

    private CountryRisk createSanctionedCountry() {
        CountryRisk country = new CountryRisk();
        country.setCountryCode("IR");
        country.setCountryName("Iran");
        country.setFatfStatus("BLACK");
        country.setRiskScore(BigDecimal.valueOf(0.95));
        country.setIsSanctioned(true);
        country.setSanctionType("OFAC");
        country.setIsActive(true);
        return country;
    }
}
