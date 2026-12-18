package com.payflow.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PotentiallyUnusualTransaction(
        String category,
        BigDecimal amount,
        LocalDate transactionDate,
        BigDecimal historicalAverage,
        BigDecimal historicalStandardDeviation,
        long historicalSampleSize) {}
