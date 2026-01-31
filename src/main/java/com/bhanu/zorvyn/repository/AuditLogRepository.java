package com.bhanu.zorvyn.repository;

import com.bhanu.zorvyn.domain.AuditLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * Reactive MongoDB Repository for AuditLog documents
 */
@Repository
public interface AuditLogRepository extends ReactiveMongoRepository<AuditLog, String> {

    Mono<AuditLog> findByTxnId(String txnId);

    Flux<AuditLog> findByPanOrderByTimestampDesc(String pan);

    Flux<AuditLog> findByPanAndTimestampBetweenOrderByTimestampDesc(
            String pan, Instant start, Instant end);

    Flux<AuditLog> findByZorvynClientIdOrderByTimestampDesc(String zorvynClientId);

    @Query("{'pan': ?0, 'decision': ?1}")
    Flux<AuditLog> findByPanAndDecision(String pan, String decision);

    @Query("{'decision': 'BLOCK', 'timestamp': {$gte: ?0, $lte: ?1}}")
    Flux<AuditLog> findBlockedTransactions(Instant start, Instant end);

    @Query("{'riskScore': {$gte: ?0}}")
    Flux<AuditLog> findHighRiskTransactions(java.math.BigDecimal minRiskScore);

    @Query(value = "{'pan': ?0}", count = true)
    Mono<Long> countByPan(String pan);

    @Query(value = "{'pan': ?0, 'timestamp': {$gte: ?1, $lte: ?2}}", count = true)
    Mono<Long> countByPanAndTimestampBetween(String pan, Instant start, Instant end);

    @Query("{'batchId': ?0}")
    Flux<AuditLog> findByBatchId(String batchId);

    Flux<AuditLog> findByTimestampBetweenOrderByTimestampDesc(Instant start, Instant end);

    @Query("{'overrideDetails': {$exists: true, $ne: null}}")
    Flux<AuditLog> findOverriddenTransactions();

    @Query("{'payeeCountry': ?0, 'timestamp': {$gte: ?1, $lte: ?2}}")
    Flux<AuditLog> findByCountryAndTimestampBetween(String countryCode, Instant start, Instant end);
}
