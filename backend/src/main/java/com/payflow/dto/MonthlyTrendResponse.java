package com.payflow.dto;

import java.time.YearMonth;
import java.util.List;

public record MonthlyTrendResponse(
        int months,
        YearMonth fromMonth,
        YearMonth throughMonth,
        List<MonthlyTrendItem> trend) {}
