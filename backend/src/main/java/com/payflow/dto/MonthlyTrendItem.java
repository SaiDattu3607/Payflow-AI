package com.payflow.dto;

import java.math.BigDecimal;
import java.time.YearMonth;

public record MonthlyTrendItem(YearMonth month, BigDecimal income, BigDecimal spending) {}
