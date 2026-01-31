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
@Table("compliance_rules")
public class ComplianceRule {

    @Id
    @Column("id")
    private Long id;

    @Column("rule_code")
    private String ruleCode;

    @Column("rule_name")
    private String ruleName;

    @Column("rule_type")
    private String ruleType; // LRS_LIMIT, FATF_COUNTRY, PURPOSE_CODE, AMOUNT_THRESHOLD, etc.

    @Column("rule_value")
    private String ruleValue; // JSON value for complex rules

    @Column("numeric_value")
    private BigDecimal numericValue; // For simple numeric rules

    @Column("risk_weight")
    private BigDecimal riskWeight; // Risk contribution when rule triggers

    @Column("action")
    private String action; // BLOCK, REVIEW, FLAG, REQUIRE_DOC

    @Column("required_documents")
    private String requiredDocuments; // JSON array

    @Column("rbi_reference")
    private String rbiReference;

    @Column("effective_from")
    private Instant effectiveFrom;

    @Column("effective_to")
    private Instant effectiveTo;

    @Column("is_active")
    private boolean active;

    @Column("priority")
    private Integer priority;

    @Column("created_at")
    private Instant createdAt;

    @Column("updated_at")
    private Instant updatedAt;

    @Column("created_by")
    private String createdBy;

    @Column("description")
    private String description;

    /**
     * Rule types for classification
     */
    public enum RuleType {
        LRS_LIMIT,
        FATF_COUNTRY,
        PURPOSE_CODE,
        AMOUNT_THRESHOLD,
        SANCTIONED_COUNTRY,
        BIC_VALIDATION,
        VELOCITY_CHECK,
        DOCUMENT_REQUIREMENT,
        CUSTOM
    }

    /**
     * Actions when rule triggers
     */
    public enum RuleAction {
        BLOCK,
        REVIEW,
        FLAG,
        REQUIRE_DOC,
        ALERT,
        LOG_ONLY
    }
}
