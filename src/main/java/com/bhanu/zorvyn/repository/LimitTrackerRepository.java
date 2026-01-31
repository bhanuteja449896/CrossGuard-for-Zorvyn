package com.bhanu.zorvyn.repository;

import com.bhanu.zorvyn.domain.LimitTracker;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * R2DBC Repository for LimitTracker entity
 */
@Repository
public interface LimitTrackerRepository extends R2dbcRepository<LimitTracker, Long> {

    Mono<LimitTracker> findByPanAndFinancialYear(String pan, String financialYear);

    Mono<LimitTracker> findByPan(String pan);

    Flux<LimitTracker> findByZorvynClientId(String zorvynClientId);

    @Query("SELECT * FROM limit_tracker WHERE pan = :pan ORDER BY last_updated DESC LIMIT 1")
    Mono<LimitTracker> findLatestByPan(String pan);

    @Query("UPDATE limit_tracker SET annual_remit_usd = annual_remit_usd + :amount, " +
           "last_updated = NOW() WHERE pan = :pan AND financial_year = :financialYear")
    Mono<Void> incrementAnnualRemit(String pan, String financialYear, java.math.BigDecimal amount);

    @Query("SELECT SUM(annual_remit_usd) FROM limit_tracker WHERE financial_year = :financialYear")
    Mono<java.math.BigDecimal> getTotalRemittanceForFY(String financialYear);

    Flux<LimitTracker> findByFinancialYear(String financialYear);

    @Query("SELECT * FROM limit_tracker WHERE risk_score >= :minRiskScore")
    Flux<LimitTracker> findHighRiskUsers(java.math.BigDecimal minRiskScore);
}
