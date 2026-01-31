package com.bhanu.zorvyn.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("country_risk")
public class CountryRisk {

    @Id
    @Column("id")
    private Long id;

    @Column("country_code")
    private String countryCode; // ISO 3166-1 alpha-2

    @Column("country_name")
    private String countryName;

    @Column("fatf_status")
    private String fatfStatus; // WHITE, GREY, BLACK

    @Column("risk_score")
    private BigDecimal riskScore; // 0.0 to 1.0

    @Column("risk_level")
    private String riskLevel; // LOW, MEDIUM, HIGH, VERY_HIGH, PROHIBITED

    @Column("is_sanctioned")
    private boolean sanctioned;

    @Column("sanction_type")
    private String sanctionType; // UN, OFAC, EU, RBI

    @Column("max_transaction_usd")
    private BigDecimal maxTransactionUsd;

    @Column("requires_enhanced_due_diligence")
    private boolean requiresEnhancedDueDiligence;

    @Column("required_documents")
    private String requiredDocuments; // JSON array

    @Column("allowed_purpose_codes")
    private String allowedPurposeCodes; // JSON array (null = all allowed)

    @Column("effective_from")
    private Instant effectiveFrom;

    @Column("effective_to")
    private Instant effectiveTo;

    @Column("is_active")
    private boolean active;

    @Column("last_review_date")
    private Instant lastReviewDate;

    @Column("source")
    private String source; // FATF, RBI, CUSTOM

    @Column("notes")
    private String notes;

    @Column("created_at")
    private Instant createdAt;

    @Column("updated_at")
    private Instant updatedAt;

    /**
     * FATF status classification
     */
    public enum FatfStatus {
        WHITE,  // Normal risk
        GREY,   // Increased monitoring
        BLACK   // High risk/Non-cooperative
    }

    /**
     * Risk level classification
     */
    public enum RiskLevel {
        LOW,
        MEDIUM,
        HIGH,
        VERY_HIGH,
        PROHIBITED
    }
}
