package com.bhanu.zorvyn.repository;

import com.bhanu.zorvyn.domain.PurposeCode;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * R2DBC Repository for PurposeCode entity
 * Supports dynamic RBI purpose code management
 */
@Repository
public interface PurposeCodeRepository extends R2dbcRepository<PurposeCode, Long> {

    Mono<PurposeCode> findByCodeAndActiveTrue(String code);

    @Query("SELECT * FROM purpose_codes WHERE code = :code " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now)")
    Mono<PurposeCode> findActiveByCode(String code, Instant now);

    Flux<PurposeCode> findByCategoryAndActiveTrue(String category);

    @Query("SELECT * FROM purpose_codes WHERE is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now)")
    Flux<PurposeCode> findAllActive(Instant now);

    @Query("SELECT * FROM purpose_codes WHERE is_lrs_applicable = true " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now)")
    Flux<PurposeCode> findLrsApplicableCodes(Instant now);

    @Query("SELECT * FROM purpose_codes WHERE requires_documentation = true " +
           "AND is_active = true")
    Flux<PurposeCode> findCodesRequiringDocumentation();

    Flux<PurposeCode> findByActiveTrue();

    @Query("SELECT code FROM purpose_codes WHERE is_active = true")
    Flux<String> findAllActiveCodes();

    @Query("SELECT EXISTS(SELECT 1 FROM purpose_codes WHERE code = :code " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now))")
    Mono<Boolean> isValidPurposeCode(String code, Instant now);
}
