package com.bhanu.zorvyn.repository;

import com.bhanu.zorvyn.domain.ComplianceRule;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * R2DBC Repository for ComplianceRule entity
 * Supports dynamic rule management for FEMA/RBI compliance
 */
@Repository
public interface ComplianceRuleRepository extends R2dbcRepository<ComplianceRule, Long> {

    Flux<ComplianceRule> findByRuleTypeAndActiveTrue(String ruleType);

    Mono<ComplianceRule> findByRuleCodeAndActiveTrue(String ruleCode);

    @Query("SELECT * FROM compliance_rules WHERE is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now) " +
           "ORDER BY priority ASC")
    Flux<ComplianceRule> findAllActiveRules(Instant now);

    @Query("SELECT * FROM compliance_rules WHERE rule_type = :ruleType " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now) " +
           "ORDER BY priority ASC")
    Flux<ComplianceRule> findActiveRulesByType(String ruleType, Instant now);

    @Query("SELECT * FROM compliance_rules WHERE rule_type = 'LRS_LIMIT' " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now) " +
           "ORDER BY priority ASC LIMIT 1")
    Mono<ComplianceRule> findCurrentLrsLimitRule(Instant now);

    @Query("SELECT * FROM compliance_rules WHERE rule_type = 'AMOUNT_THRESHOLD' " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now)")
    Flux<ComplianceRule> findAmountThresholdRules(Instant now);

    Flux<ComplianceRule> findByActiveTrue();

    @Query("UPDATE compliance_rules SET is_active = false, updated_at = NOW() WHERE id = :id")
    Mono<Void> deactivateRule(Long id);

    @Query("SELECT DISTINCT rule_type FROM compliance_rules WHERE is_active = true")
    Flux<String> findDistinctActiveRuleTypes();
}
