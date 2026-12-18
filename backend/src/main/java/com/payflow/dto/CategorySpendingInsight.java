package com.payflow.dto;

import java.math.BigDecimal;

public record CategorySpendingInsight(
        String category,
        BigDecimal currentMonthSpending,
        BigDecimal previousMonthSpending,
        BigDecimal changePercent,
        boolean increasedComparedToPreviousMonth,
        long activeMonthsInRecentThreeMonths,
        long transactionCountInRecentThreeMonths) {}
