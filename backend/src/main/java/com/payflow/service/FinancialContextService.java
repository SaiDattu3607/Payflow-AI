package com.payflow.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import com.payflow.dto.AnalyticsSummaryResponse;
import com.payflow.dto.CategorySpendingInsight;
import com.payflow.dto.CategorySpendingResponse;
import com.payflow.dto.FinancialContext;
import com.payflow.dto.MonthlyTrendResponse;
import com.payflow.dto.PotentiallyUnusualTransaction;
import com.payflow.repository.WalletTransactionRepository;
import com.payflow.repository.WalletTransactionRepository.CategorySpendingInsightProjection;
import com.payflow.repository.WalletTransactionRepository.PotentiallyUnusualTransactionProjection;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FinancialContextService {

    private final AnalyticsService analyticsService;
    private final WalletTransactionRepository transactionRepository;

    public FinancialContextService(
            AnalyticsService analyticsService, WalletTransactionRepository transactionRepository) {
        this.analyticsService = analyticsService;
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public FinancialContext getContext(UUID userId, String requestedMonth) {
        AnalyticsSummaryResponse summary = analyticsService.summary(userId, requestedMonth);
        YearMonth month = summary.month();
        CategorySpendingResponse categories =
                analyticsService.categories(userId, month.toString());
        MonthlyTrendResponse trend =
                analyticsService.monthlyTrend(userId, 6, month.toString());
        Instant recentFrom = startOfMonth(month.minusMonths(2));
        Instant previousFrom = startOfMonth(month.minusMonths(1));
        Instant monthStart = startOfMonth(month);
        Instant monthEnd = startOfMonth(month.plusMonths(1));
        String largestCategory = categories.categories().isEmpty()
                ? null
                : categories.categories().getFirst().category();
        List<CategorySpendingInsight> categoryTrends = transactionRepository.categorySpendingInsights(
                        userId, recentFrom, previousFrom, monthStart, monthEnd)
                .stream()
                .map(this::categoryInsight)
                .toList();
        List<PotentiallyUnusualTransaction> unusualTransactions =
                transactionRepository.findPotentiallyUnusualSpending(
                                userId, startOfMonth(month.minusMonths(6)), monthStart, monthEnd)
                        .stream()
                        .map(this::unusualTransaction)
                        .toList();

        return new FinancialContext(
                "INR",
                summary.month(),
                summary.totalIncome(),
                summary.totalSpending(),
                summary.netAmount(),
                summary.transactionCount(),
                summary.transactionCount() > 0,
                summary.previousMonth(),
                summary.previousIncome(),
                summary.previousSpending(),
                summary.previousNetAmount(),
                summary.previousTransactionCount(),
                summary.incomeChangePercent(),
                summary.spendingChangePercent(),
                categories.categories(),
                largestCategory,
                trend.trend(),
                categoryTrends,
                unusualTransactions);
    }

    private CategorySpendingInsight categoryInsight(CategorySpendingInsightProjection projection) {
        BigDecimal current = value(projection.getCurrentSpending());
        BigDecimal previous = value(projection.getPreviousSpending());
        long activeMonths = value(projection.getActiveMonths());
        return new CategorySpendingInsight(
                projection.getCategory(),
                current,
                previous,
                percentageChange(current, previous),
                current.compareTo(previous) > 0,
                activeMonths,
                value(projection.getRecentTransactionCount()));
    }

    private PotentiallyUnusualTransaction unusualTransaction(
            PotentiallyUnusualTransactionProjection projection) {
        return new PotentiallyUnusualTransaction(
                projection.getCategory(),
                projection.getAmount(),
                projection.getTransactionDate(),
                projection.getHistoricalAverage(),
                projection.getHistoricalStandardDeviation(),
                value(projection.getHistoricalSampleSize()));
    }

    private Instant startOfMonth(YearMonth month) {
        LocalDate firstDay = month.atDay(1);
        return firstDay.atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    private BigDecimal percentageChange(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) {
            return current.signum() == 0 ? BigDecimal.ZERO.setScale(2) : null;
        }
        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous.abs(), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal value(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    private long value(Long number) {
        return number == null ? 0 : number;
    }
}
