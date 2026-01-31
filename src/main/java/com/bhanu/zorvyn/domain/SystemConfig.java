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
@Table("system_config")
public class SystemConfig {

    @Id
    @Column("id")
    private Long id;

    @Column("config_key")
    private String configKey;

    @Column("config_value")
    private String configValue;

    @Column("value_type")
    private String valueType; // STRING, NUMBER, BOOLEAN, JSON

    @Column("category")
    private String category; // LRS, FEMA, FATF, RATE_LIMIT, SYSTEM

    @Column("description")
    private String description;

    @Column("is_encrypted")
    private boolean encrypted;

    @Column("is_active")
    private boolean active;

    @Column("effective_from")
    private Instant effectiveFrom;

    @Column("effective_to")
    private Instant effectiveTo;

    @Column("created_at")
    private Instant createdAt;

    @Column("updated_at")
    private Instant updatedAt;

    @Column("updated_by")
    private String updatedBy;

    // Config keys
    public static final String LRS_ANNUAL_LIMIT_USD = "LRS_ANNUAL_LIMIT_USD";
    public static final String FORM_A2_THRESHOLD_USD = "FORM_A2_THRESHOLD_USD";
    public static final String HIGH_RISK_THRESHOLD = "HIGH_RISK_THRESHOLD";
    public static final String RATE_LIMIT_PER_PAN = "RATE_LIMIT_PER_PAN";
    public static final String RATE_LIMIT_WINDOW_SECONDS = "RATE_LIMIT_WINDOW_SECONDS";
    public static final String REGULATION_VERSION = "REGULATION_VERSION";
    public static final String USD_INR_RATE = "USD_INR_RATE";
    public static final String KAFKA_ENABLED = "KAFKA_ENABLED";
    public static final String WEBHOOK_ENABLED = "WEBHOOK_ENABLED";
    public static final String AUDIT_RETENTION_DAYS = "AUDIT_RETENTION_DAYS";
}
