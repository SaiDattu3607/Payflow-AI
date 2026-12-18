package com.payflow.repository;

import java.util.Optional;
import java.util.UUID;

import com.payflow.entity.WalletTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.EntityGraph;

public interface WalletTransactionRepository
        extends JpaRepository<WalletTransaction, UUID>, JpaSpecificationExecutor<WalletTransaction> {

    @Override
    @EntityGraph(attributePaths = {"sender", "receiver", "category"})
    Page<WalletTransaction> findAll(Specification<WalletTransaction> specification, Pageable pageable);

    Optional<WalletTransaction> findByInitiatedBy_IdAndIdempotencyKey(UUID userId, String idempotencyKey);

    long countByInitiatedBy_Id(UUID userId);

    @Query("""
            select t
            from WalletTransaction t
            where t.id = :transactionId
                and (t.sender.id = :userId or t.receiver.id = :userId)
            """)
    Optional<WalletTransaction> findVisibleToUser(
            @Param("transactionId") UUID transactionId, @Param("userId") UUID userId);

    @Query(value = """
            SELECT
                COALESCE(SUM(CASE
                    WHEN transaction_type = 'DEPOSIT' AND receiver_id = :userId THEN amount
                    ELSE 0
                END), 0) AS income,
                COALESCE(SUM(CASE
                    WHEN transaction_type = 'TRANSFER' AND sender_id = :userId THEN amount
                    ELSE 0
                END), 0) AS spending,
                COUNT(*) AS transaction_count
            FROM transactions
            WHERE status = 'COMPLETED'
                AND (sender_id = :userId OR receiver_id = :userId)
                AND created_at >= :fromInclusive
                AND created_at < :toExclusive
            """, nativeQuery = true)
    MonthlyTotalsProjection summarize(
            @Param("userId") UUID userId,
            @Param("fromInclusive") java.time.Instant fromInclusive,
            @Param("toExclusive") java.time.Instant toExclusive);

    @Query(value = """
            SELECT COALESCE(c.name, 'Other') AS category, SUM(t.amount) AS amount
            FROM transactions t
            LEFT JOIN categories c ON c.id = t.category_id
            WHERE t.sender_id = :userId
                AND t.transaction_type = 'TRANSFER'
                AND t.status = 'COMPLETED'
                AND t.created_at >= :fromInclusive
                AND t.created_at < :toExclusive
            GROUP BY c.name
            ORDER BY SUM(t.amount) DESC, COALESCE(c.name, 'Other')
            """, nativeQuery = true)
    java.util.List<CategorySpendingProjection> summarizeSpendingByCategory(
            @Param("userId") UUID userId,
            @Param("fromInclusive") java.time.Instant fromInclusive,
            @Param("toExclusive") java.time.Instant toExclusive);

    @Query(value = """
            SELECT
                COALESCE(c.name, 'Other') AS category,
                COALESCE(SUM(CASE
                    WHEN t.created_at >= :currentFrom AND t.created_at < :toExclusive THEN t.amount
                    ELSE 0
                END), 0) AS "currentSpending",
                COALESCE(SUM(CASE
                    WHEN t.created_at >= :previousFrom AND t.created_at < :currentFrom THEN t.amount
                    ELSE 0
                END), 0) AS "previousSpending",
                COUNT(DISTINCT CASE
                    WHEN t.created_at >= :recentFrom AND t.created_at < :toExclusive
                    THEN DATE_TRUNC('month', t.created_at AT TIME ZONE 'UTC')
                END) AS "activeMonths",
                COUNT(*) AS "recentTransactionCount"
            FROM transactions t
            LEFT JOIN categories c ON c.id = t.category_id
            WHERE t.sender_id = :userId
                AND t.transaction_type = 'TRANSFER'
                AND t.status = 'COMPLETED'
                AND t.created_at >= :recentFrom
                AND t.created_at < :toExclusive
            GROUP BY c.name
            ORDER BY "currentSpending" DESC, category
            """, nativeQuery = true)
    java.util.List<CategorySpendingInsightProjection> categorySpendingInsights(
            @Param("userId") UUID userId,
            @Param("recentFrom") java.time.Instant recentFrom,
            @Param("previousFrom") java.time.Instant previousFrom,
            @Param("currentFrom") java.time.Instant currentFrom,
            @Param("toExclusive") java.time.Instant toExclusive);

    @Query(value = """
            WITH historical_category_stats AS (
                SELECT
                    category_id,
                    AVG(amount) AS historical_average,
                    COALESCE(STDDEV_POP(amount), 0) AS historical_standard_deviation,
                    COUNT(*) AS historical_sample_size
                FROM transactions
                WHERE sender_id = :userId
                    AND transaction_type = 'TRANSFER'
                    AND status = 'COMPLETED'
                    AND created_at >= :historyFrom
                    AND created_at < :monthStart
                GROUP BY category_id
                HAVING COUNT(*) >= 3
            )
            SELECT
                COALESCE(c.name, 'Other') AS category,
                t.amount AS amount,
                (t.created_at AT TIME ZONE 'UTC')::date AS "transactionDate",
                stats.historical_average AS "historicalAverage",
                stats.historical_standard_deviation AS "historicalStandardDeviation",
                stats.historical_sample_size AS "historicalSampleSize"
            FROM transactions t
            JOIN historical_category_stats stats
                ON t.category_id IS NOT DISTINCT FROM stats.category_id
            LEFT JOIN categories c ON c.id = t.category_id
            WHERE t.sender_id = :userId
                AND t.transaction_type = 'TRANSFER'
                AND t.status = 'COMPLETED'
                AND t.created_at >= :monthStart
                AND t.created_at < :monthEnd
                AND t.amount > stats.historical_average + 2 * stats.historical_standard_deviation
            ORDER BY t.amount DESC
            LIMIT 10
            """, nativeQuery = true)
    java.util.List<PotentiallyUnusualTransactionProjection> findPotentiallyUnusualSpending(
            @Param("userId") UUID userId,
            @Param("historyFrom") java.time.Instant historyFrom,
            @Param("monthStart") java.time.Instant monthStart,
            @Param("monthEnd") java.time.Instant monthEnd);

    @Query(value = """
            SELECT
                TO_CHAR(DATE_TRUNC('month', t.created_at AT TIME ZONE 'UTC'), 'YYYY-MM') AS month,
                COALESCE(SUM(CASE
                    WHEN t.transaction_type = 'DEPOSIT' AND t.receiver_id = :userId THEN t.amount
                    ELSE 0
                END), 0) AS income,
                COALESCE(SUM(CASE
                    WHEN t.transaction_type = 'TRANSFER' AND t.sender_id = :userId THEN t.amount
                    ELSE 0
                END), 0) AS spending
            FROM transactions t
            WHERE t.status = 'COMPLETED'
                AND (t.sender_id = :userId OR t.receiver_id = :userId)
                AND t.created_at >= :fromInclusive
                AND t.created_at < :toExclusive
            GROUP BY DATE_TRUNC('month', t.created_at AT TIME ZONE 'UTC')
            ORDER BY DATE_TRUNC('month', t.created_at AT TIME ZONE 'UTC')
            """, nativeQuery = true)
    java.util.List<MonthlyTrendProjection> monthlyTrend(
            @Param("userId") UUID userId,
            @Param("fromInclusive") java.time.Instant fromInclusive,
            @Param("toExclusive") java.time.Instant toExclusive);

    interface MonthlyTotalsProjection {
        java.math.BigDecimal getIncome();

        java.math.BigDecimal getSpending();

        Long getTransactionCount();
    }

    interface CategorySpendingProjection {
        String getCategory();

        java.math.BigDecimal getAmount();
    }

    interface CategorySpendingInsightProjection {
        String getCategory();

        java.math.BigDecimal getCurrentSpending();

        java.math.BigDecimal getPreviousSpending();

        Long getActiveMonths();

        Long getRecentTransactionCount();
    }

    interface PotentiallyUnusualTransactionProjection {
        String getCategory();

        java.math.BigDecimal getAmount();

        java.time.LocalDate getTransactionDate();

        java.math.BigDecimal getHistoricalAverage();

        java.math.BigDecimal getHistoricalStandardDeviation();

        Long getHistoricalSampleSize();
    }

    interface MonthlyTrendProjection {
        String getMonth();

        java.math.BigDecimal getIncome();

        java.math.BigDecimal getSpending();
    }
}
