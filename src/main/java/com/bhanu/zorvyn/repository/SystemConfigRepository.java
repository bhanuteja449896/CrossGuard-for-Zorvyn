package com.bhanu.zorvyn.repository;

import com.bhanu.zorvyn.domain.SystemConfig;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * R2DBC Repository for SystemConfig entity
 * Central configuration management for all dynamic parameters
 */
@Repository
public interface SystemConfigRepository extends R2dbcRepository<SystemConfig, Long> {

    Mono<SystemConfig> findByConfigKeyAndActiveTrue(String configKey);

    @Query("SELECT * FROM system_config WHERE config_key = :configKey " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now)")
    Mono<SystemConfig> findActiveByKey(String configKey, Instant now);

    Flux<SystemConfig> findByCategoryAndActiveTrue(String category);

    @Query("SELECT * FROM system_config WHERE category = :category " +
           "AND is_active = true " +
           "AND (effective_from IS NULL OR effective_from <= :now) " +
           "AND (effective_to IS NULL OR effective_to >= :now)")
    Flux<SystemConfig> findActiveByCategory(String category, Instant now);

    Flux<SystemConfig> findByActiveTrue();

    @Query("UPDATE system_config SET config_value = :value, updated_at = NOW(), " +
           "updated_by = :updatedBy WHERE config_key = :configKey")
    Mono<Void> updateConfigValue(String configKey, String value, String updatedBy);

    @Query("SELECT config_value FROM system_config WHERE config_key = :configKey " +
           "AND is_active = true")
    Mono<String> getConfigValue(String configKey);

    @Query("SELECT DISTINCT category FROM system_config WHERE is_active = true")
    Flux<String> findDistinctCategories();
}
