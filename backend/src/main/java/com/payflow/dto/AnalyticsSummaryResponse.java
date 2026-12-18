package com.payflow.dto;

import java.math.BigDecimal;
import java.time.YearMonth;

public record AnalyticsSummaryResponse(
        YearMonth month,
        BigDecimal totalIncome,
        BigDecimal totalSpending,
        BigDecimal netAmount,
        long transactionCount,
        YearMonth previousMonth,
        BigDecimal previousIncome,
        BigDecimal previousSpending,
        BigDecimal previousNetAmount,
        long previousTransactionCount,
        BigDecimal incomeChangePercent,
        BigDecimal spendingChangePercent,
        BigDecimal netChangePercent) {}
