package com.payflow.dto;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

public record FinancialContext(
        String currency,
        YearMonth month,
        BigDecimal totalIncome,
        BigDecimal totalSpending,
        BigDecimal netAmount,
        long transactionCount,
        boolean hasCurrentMonthActivity,
        YearMonth previousMonth,
        BigDecimal previousIncome,
        BigDecimal previousSpending,
        BigDecimal previousNetAmount,
        long previousTransactionCount,
        BigDecimal incomeChangePercent,
        BigDecimal spendingChangePercent,
        List<CategorySpendingItem> categorySpending,
        String largestSpendingCategory,
        List<MonthlyTrendItem> monthlyTrend,
        List<CategorySpendingInsight> categoryTrends,
        List<PotentiallyUnusualTransaction> potentiallyUnusualTransactions) {}
