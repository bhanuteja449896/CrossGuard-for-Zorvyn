package com.bhanu.zorvyn.service;

import com.bhanu.zorvyn.domain.CountryRisk;
import com.bhanu.zorvyn.domain.PurposeCode;
import com.bhanu.zorvyn.dto.ValidateRequest;
import com.bhanu.zorvyn.dto.ValidateResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RiskEngine {

    private final DynamicConfigService dynamicConfigService;

    // Risk weights (can also be made dynamic)
    private static final BigDecimal LRS_EXCEED_WEIGHT = new BigDecimal("0.40");
    private static final BigDecimal HIGH_RISK_COUNTRY_WEIGHT = new BigDecimal("0.30");
    private static final BigDecimal SANCTIONED_COUNTRY_WEIGHT = new BigDecimal("0.50");
    private static final BigDecimal INVALID_PURPOSE_WEIGHT = new BigDecimal("0.25");
    private static final BigDecimal LARGE_AMOUNT_WEIGHT = new BigDecimal("0.15");

    public Mono<RiskAssessment> assessRisk(ValidateRequest request) {
        log.debug("Starting risk assessment for PAN: {}", maskPan(request.getPan()));

        return Mono.zip(
            // Fetch all dynamic configurations in parallel
            dynamicConfigService.getLrsAnnualLimit(),
            dynamicConfigService.getFormA2Threshold(),
            dynamicConfigService.getCountryRisk(request.getPayeeCountry()),
            dynamicConfigService.getPurposeCode(request.getPurposeCode()),
            dynamicConfigService.getRegulationVersion()
        ).flatMap(tuple -> {
            BigDecimal lrsLimit = tuple.getT1();
            BigDecimal formA2Threshold = tuple.getT2();
            CountryRisk countryRisk = tuple.getT3();
            PurposeCode purposeCode = tuple.getT4();
            String regulationVersion = tuple.getT5();

            return evaluateAllRules(request, lrsLimit, formA2Threshold, countryRisk, purposeCode, regulationVersion);
        }).onErrorResume(e -> {
            log.error("Error during risk assessment", e);
            return Mono.just(RiskAssessment.builder()
                .status(ValidateResponse.ValidationStatus.REVIEW)
                .riskScore(new BigDecimal("0.5"))
                .reasons(List.of("ASSESSMENT_ERROR: " + e.getMessage()))
                .requiredDocs(List.of("Manual_Review_Required"))
                .build());
        });
    }

    private Mono<RiskAssessment> evaluateAllRules(
            ValidateRequest request,
            BigDecimal lrsLimit,
            BigDecimal formA2Threshold,
            CountryRisk countryRisk,
            PurposeCode purposeCode,
            String regulationVersion) {

        List<RuleEvaluation> evaluations = new ArrayList<>();
        List<String> reasons = new ArrayList<>();
        List<String> requiredDocs = new ArrayList<>();
        BigDecimal totalRisk = BigDecimal.ZERO;
        boolean shouldBlock = false;
        String rbiRef = null;

        // Rule 1: LRS Limit Check (Dynamic)
        BigDecimal totalRemittance = request.getAnnualRemitYTD().add(request.getAmountUSD());
        boolean lrsExceeded = totalRemittance.compareTo(lrsLimit) > 0;
        
        RuleEvaluation lrsEval = RuleEvaluation.builder()
            .ruleId("LRS_LIMIT_CHECK")
            .ruleName("LRS Annual Limit")
            .passed(!lrsExceeded)
            .riskContribution(lrsExceeded ? LRS_EXCEED_WEIGHT : BigDecimal.ZERO)
            .message(lrsExceeded ? 
                String.format("Total remittance $%s exceeds LRS limit of $%s", totalRemittance, lrsLimit) :
                "Within LRS limit")
            .build();
        evaluations.add(lrsEval);

        if (lrsExceeded) {
            shouldBlock = true;
            reasons.add("EXCEEDS_LRS_LIMIT");
            totalRisk = totalRisk.add(LRS_EXCEED_WEIGHT);
            rbiRef = "LRS_" + lrsLimit.intValue() / 1000 + "K_2026";
            requiredDocs.add("RBI_Prior_Approval");
        }

        // Rule 2: FATF Country Risk Check (Dynamic)
        boolean isHighRiskCountry = countryRisk != null && 
            ("GREY".equals(countryRisk.getFatfStatus()) || "BLACK".equals(countryRisk.getFatfStatus()));
        boolean isSanctioned = countryRisk != null && countryRisk.isSanctioned();

        RuleEvaluation countryEval = RuleEvaluation.builder()
            .ruleId("COUNTRY_RISK_CHECK")
            .ruleName("Country Risk Assessment")
            .passed(!isHighRiskCountry && !isSanctioned)
            .riskContribution(
                isSanctioned ? SANCTIONED_COUNTRY_WEIGHT :
                (isHighRiskCountry ? HIGH_RISK_COUNTRY_WEIGHT : BigDecimal.ZERO))
            .message(buildCountryRiskMessage(countryRisk))
            .build();
        evaluations.add(countryEval);

        if (isSanctioned) {
            shouldBlock = true;
            reasons.add("SANCTIONED_COUNTRY");
            totalRisk = totalRisk.add(SANCTIONED_COUNTRY_WEIGHT);
        } else if (isHighRiskCountry) {
            reasons.add("HIGH_RISK_COUNTRY");
            totalRisk = totalRisk.add(HIGH_RISK_COUNTRY_WEIGHT);
            if (countryRisk.isRequiresEnhancedDueDiligence()) {
                requiredDocs.add("Enhanced_Due_Diligence_Form");
            }
        }

        // Rule 3: Purpose Code Validation (Dynamic)
        boolean invalidPurposeCode = purposeCode == null || !purposeCode.isActive();
        
        RuleEvaluation purposeEval = RuleEvaluation.builder()
            .ruleId("PURPOSE_CODE_CHECK")
            .ruleName("RBI Purpose Code Validation")
            .passed(!invalidPurposeCode)
            .riskContribution(invalidPurposeCode ? INVALID_PURPOSE_WEIGHT : BigDecimal.ZERO)
            .message(invalidPurposeCode ? 
                "Invalid or inactive RBI purpose code: " + request.getPurposeCode() :
                "Valid purpose code: " + purposeCode.getDescription())
            .build();
        evaluations.add(purposeEval);

        if (invalidPurposeCode) {
            shouldBlock = true;
            reasons.add("INVALID_PURPOSE_CODE");
            totalRisk = totalRisk.add(INVALID_PURPOSE_WEIGHT);
        } else if (purposeCode.isRequiresDocumentation()) {
            // Add required documents from purpose code
            addDocumentsFromJson(purposeCode.getRequiredDocuments(), requiredDocs);
        }

        // Rule 4: Amount Threshold Check (Dynamic)
        boolean exceedsFormA2Threshold = request.getAmountUSD().compareTo(formA2Threshold) > 0;
        
        RuleEvaluation amountEval = RuleEvaluation.builder()
            .ruleId("AMOUNT_THRESHOLD_CHECK")
            .ruleName("Form A2 Threshold")
            .passed(true) // This rule doesn't block, just requires docs
            .riskContribution(exceedsFormA2Threshold ? LARGE_AMOUNT_WEIGHT : BigDecimal.ZERO)
            .message(exceedsFormA2Threshold ?
                String.format("Amount $%s exceeds Form A2 threshold of $%s", request.getAmountUSD(), formA2Threshold) :
                "Within Form A2 threshold")
            .build();
        evaluations.add(amountEval);

        if (exceedsFormA2Threshold) {
            requiredDocs.add("Form_A2");
            requiredDocs.add("Invoice");
            requiredDocs.add("Contract");
            totalRisk = totalRisk.add(LARGE_AMOUNT_WEIGHT);
        }

        // Rule 5: SWIFT BIC Validation
        if (request.getSwiftMT103() != null) {
            RuleEvaluation swiftEval = validateSwiftDetails(request.getSwiftMT103());
            evaluations.add(swiftEval);
            if (!swiftEval.isPassed()) {
                reasons.add("INVALID_SWIFT_DETAILS");
                totalRisk = totalRisk.add(swiftEval.getRiskContribution());
            }
        }

        // Rule 6: Country-specific restrictions (Dynamic)
        if (countryRisk != null && countryRisk.getAllowedPurposeCodes() != null) {
            boolean purposeAllowedForCountry = checkPurposeAllowedForCountry(
                request.getPurposeCode(), countryRisk.getAllowedPurposeCodes());
            
            if (!purposeAllowedForCountry) {
                RuleEvaluation restrictionEval = RuleEvaluation.builder()
                    .ruleId("COUNTRY_PURPOSE_RESTRICTION")
                    .ruleName("Country-Specific Purpose Restriction")
                    .passed(false)
                    .riskContribution(new BigDecimal("0.20"))
                    .message("Purpose code not allowed for country: " + request.getPayeeCountry())
                    .build();
                evaluations.add(restrictionEval);
                shouldBlock = true;
                reasons.add("PURPOSE_NOT_ALLOWED_FOR_COUNTRY");
                totalRisk = totalRisk.add(new BigDecimal("0.20"));
            }
        }

        // Cap risk score at 1.0
        totalRisk = totalRisk.min(BigDecimal.ONE).setScale(2, RoundingMode.HALF_UP);

        // Determine final status
        ValidateResponse.ValidationStatus status;
        if (shouldBlock) {
            status = ValidateResponse.ValidationStatus.BLOCK;
        } else if (totalRisk.compareTo(new BigDecimal("0.5")) > 0) {
            status = ValidateResponse.ValidationStatus.REVIEW;
        } else {
            status = ValidateResponse.ValidationStatus.APPROVE;
        }

        // Calculate remaining limit
        BigDecimal remainingLimit = lrsLimit.subtract(totalRemittance).max(BigDecimal.ZERO);

        return Mono.just(RiskAssessment.builder()
            .status(status)
            .riskScore(totalRisk)
            .reasons(reasons.isEmpty() ? List.of("COMPLIANT") : reasons)
            .requiredDocs(requiredDocs.stream().distinct().toList())
            .rbiRef(rbiRef != null ? rbiRef : "N/A")
            .remainingLimit(remainingLimit)
            .ruleEvaluations(evaluations)
            .regulationVersion(regulationVersion)
            .build());
    }

    private RuleEvaluation validateSwiftDetails(ValidateRequest.SwiftMT103 swift) {
        boolean valid = true;
        StringBuilder message = new StringBuilder();

        // Basic BIC format validation
        if (!isValidBic(swift.getSender())) {
            valid = false;
            message.append("Invalid sender BIC. ");
        }
        if (!isValidBic(swift.getReceiver())) {
            valid = false;
            message.append("Invalid receiver BIC. ");
        }
        if (!isValidCurrency(swift.getCurrency())) {
            valid = false;
            message.append("Invalid currency code. ");
        }

        return RuleEvaluation.builder()
            .ruleId("SWIFT_VALIDATION")
            .ruleName("SWIFT MT103 Validation")
            .passed(valid)
            .riskContribution(valid ? BigDecimal.ZERO : new BigDecimal("0.10"))
            .message(valid ? "SWIFT details validated" : message.toString().trim())
            .build();
    }

    private boolean isValidBic(String bic) {
        if (bic == null) return false;
        // BIC format: 4 letters (bank code) + 2 letters (country) + 2 letters/digits (location) + optional 3 chars (branch)
        return bic.matches("^[A-Z]{6}[A-Z0-9]{2}([A-Z0-9]{3})?$");
    }

    private boolean isValidCurrency(String currency) {
        if (currency == null) return false;
        // ISO 4217 currency codes are 3 uppercase letters
        return currency.matches("^[A-Z]{3}$");
    }

    private String buildCountryRiskMessage(CountryRisk countryRisk) {
        if (countryRisk == null) {
            return "Country not found in risk database";
        }
        return String.format("Country: %s, FATF Status: %s, Risk Score: %s, Sanctioned: %s",
            countryRisk.getCountryName(),
            countryRisk.getFatfStatus(),
            countryRisk.getRiskScore(),
            countryRisk.isSanctioned());
    }

    private boolean checkPurposeAllowedForCountry(String purposeCode, String allowedPurposeCodes) {
        if (allowedPurposeCodes == null || allowedPurposeCodes.isEmpty()) {
            return true; // All purposes allowed if not specified
        }
        // Simple JSON array check - in production, use proper JSON parsing
        return allowedPurposeCodes.contains(purposeCode);
    }

    private void addDocumentsFromJson(String documentsJson, List<String> requiredDocs) {
        if (documentsJson == null || documentsJson.isEmpty()) {
            return;
        }
        // Simple parsing - in production, use proper JSON parsing
        String[] docs = documentsJson.replace("[", "").replace("]", "").replace("\"", "").split(",");
        for (String doc : docs) {
            if (!doc.trim().isEmpty()) {
                requiredDocs.add(doc.trim());
            }
        }
    }

    private String maskPan(String pan) {
        if (pan == null || pan.length() < 4) return "****";
        return pan.substring(0, 4) + "******";
    }

    /**
     * Risk Assessment Result
     */
    @Data
    @Builder
    @AllArgsConstructor
    public static class RiskAssessment {
        private ValidateResponse.ValidationStatus status;
        private BigDecimal riskScore;
        private List<String> reasons;
        private List<String> requiredDocs;
        private String rbiRef;
        private BigDecimal remainingLimit;
        private List<RuleEvaluation> ruleEvaluations;
        private String regulationVersion;
    }

    /**
     * Individual Rule Evaluation
     */
    @Data
    @Builder
    @AllArgsConstructor
    public static class RuleEvaluation {
        private String ruleId;
        private String ruleName;
        private boolean passed;
        private BigDecimal riskContribution;
        private String message;
    }
}
