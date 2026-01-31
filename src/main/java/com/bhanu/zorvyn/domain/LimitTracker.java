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
@Table("limit_tracker")
public class LimitTracker {

    @Id
    @Column("id")
    private Long id;

    @Column("pan")
    private String pan;

    @Column("annual_remit_usd")
    private BigDecimal annualRemitUsd;

    @Column("financial_year")
    private String financialYear;

    @Column("risk_score")
    private BigDecimal riskScore;

    @Column("last_updated")
    private Instant lastUpdated;

    @Column("required_docs")
    private String requiredDocs; // JSON array stored as text

    @Column("created_at")
    private Instant createdAt;

    @Column("zorvyn_client_id")
    private String zorvynClientId;
}
