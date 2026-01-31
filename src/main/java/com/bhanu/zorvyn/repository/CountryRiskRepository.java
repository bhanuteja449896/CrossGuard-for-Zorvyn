package com.bhanu.zorvyn.repository;

import com.bhanu.zorvyn.domain.CountryRisk;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * R2DBC Repository for CountryRisk entity
 * Supports dynamic FATF grey/black list management
 */
@Repository
public interface CountryRiskRepository extends R2dbcRepository<CountryRisk, Long> {

    Mono<CountryRisk> findByCountryCodeAndActiveTrue(String countryCode);

    @Query("SELECT * FROM country_risk WHERE country_code = :countryCode " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now)")
    Mono<CountryRisk> findActiveByCountryCode(String countryCode, Instant now);

    @Query("SELECT * FROM country_risk WHERE fatf_status = :fatfStatus " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now)")
    Flux<CountryRisk> findByFatfStatus(String fatfStatus, Instant now);

    @Query("SELECT * FROM country_risk WHERE fatf_status IN ('GREY', 'BLACK') " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now)")
    Flux<CountryRisk> findHighRiskCountries(Instant now);

    @Query("SELECT * FROM country_risk WHERE is_sanctioned = true " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now)")
    Flux<CountryRisk> findSanctionedCountries(Instant now);

    @Query("SELECT * FROM country_risk WHERE risk_level IN ('HIGH', 'VERY_HIGH', 'PROHIBITED') " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now)")
    Flux<CountryRisk> findCountriesRequiringEnhancedDueDiligence(Instant now);

    Flux<CountryRisk> findByActiveTrue();

    @Query("SELECT country_code FROM country_risk WHERE is_active = true")
    Flux<String> findAllActiveCountryCodes();

    @Query("UPDATE country_risk SET fatf_status = :newStatus, risk_score = :riskScore, " +
           "updated_at = NOW() WHERE country_code = :countryCode")
    Mono<Void> updateFatfStatus(String countryCode, String newStatus, java.math.BigDecimal riskScore);
}
