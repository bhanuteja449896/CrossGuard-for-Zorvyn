package com.bhanu.zorvyn.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("purpose_codes")
public class PurposeCode {

    @Id
    @Column("id")
    private Long id;

    @Column("code")
    private String code;

    @Column("category")
    private String category; // P (Personal), S (Services), C (Capital)

    @Column("description")
    private String description;

    @Column("full_description")
    private String fullDescription;

    @Column("requires_documentation")
    private boolean requiresDocumentation;

    @Column("required_documents")
    private String requiredDocuments; // JSON array

    @Column("max_amount_usd")
    private Double maxAmountUsd;

    @Column("allowed_countries")
    private String allowedCountries; // JSON array (null = all allowed)

    @Column("restricted_countries")
    private String restrictedCountries; // JSON array

    @Column("is_lrs_applicable")
    private boolean lrsApplicable;

    @Column("is_active")
    private boolean active;

    @Column("effective_from")
    private Instant effectiveFrom;

    @Column("effective_to")
    private Instant effectiveTo;

    @Column("rbi_circular_ref")
    private String rbiCircularRef;

    @Column("notes")
    private String notes;

    @Column("created_at")
    private Instant createdAt;

    @Column("updated_at")
    private Instant updatedAt;

    /**
     * Purpose code categories
     */
    public enum Category {
        P("Personal Remittances"),
        S("Service Payments"),
        C("Capital Account"),
        G("Gift/Donation"),
        I("Investment"),
        T("Trade");

        private final String description;

        Category(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }
}
