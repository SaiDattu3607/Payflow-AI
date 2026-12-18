package com.payflow.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.payflow.dto.AnalyticsSummaryResponse;
import com.payflow.dto.CategorySpendingItem;
import com.payflow.dto.CategorySpendingResponse;
import com.payflow.dto.MonthlyTrendItem;
import com.payflow.dto.MonthlyTrendResponse;
import com.payflow.exception.InvalidRequestException;
import com.payflow.repository.WalletTransactionRepository;
import com.payflow.repository.WalletTransactionRepository.CategorySpendingProjection;
import com.payflow.repository.WalletTransactionRepository.MonthlyTotalsProjection;
import com.payflow.repository.WalletTransactionRepository.MonthlyTrendProjection;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private final WalletTransactionRepository transactionRepository;

    public AnalyticsService(WalletTransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsSummaryResponse summary(UUID userId, String requestedMonth) {
        YearMonth month = resolveMonth(requestedMonth);
        YearMonth previousMonth = month.minusMonths(1);
        MonthlyTotalsProjection current = totals(userId, month);
        MonthlyTotalsProjection previous = totals(userId, previousMonth);
        BigDecimal currentIncome = value(current.getIncome());
        BigDecimal currentSpending = value(current.getSpending());
        BigDecimal previousIncome = value(previous.getIncome());
        BigDecimal previousSpending = value(previous.getSpending());
        BigDecimal currentNet = currentIncome.subtract(currentSpending);
        BigDecimal previousNet = previousIncome.subtract(previousSpending);

        return new AnalyticsSummaryResponse(
                month,
                currentIncome,
                currentSpending,
                currentNet,
                current.getTransactionCount(),
                previousMonth,
                previousIncome,
                previousSpending,
                previousNet,
                previous.getTransactionCount(),
                percentageChange(currentIncome, previousIncome),
                percentageChange(currentSpending, previousSpending),
                percentageChange(currentNet, previousNet));
    }

    @Transactional(readOnly = true)
    public CategorySpendingResponse categories(UUID userId, String requestedMonth) {
        YearMonth month = resolveMonth(requestedMonth);
        List<CategorySpendingItem> categories = transactionRepository.summarizeSpendingByCategory(
                        userId, startOfMonth(month), startOfMonth(month.plusMonths(1)))
                .stream()
                .map(this::categoryItem)
                .toList();
        return new CategorySpendingResponse(month, categories);
    }

    @Transactional(readOnly = true)
    public MonthlyTrendResponse monthlyTrend(UUID userId, int months) {
        return monthlyTrend(userId, months, null);
    }

    @Transactional(readOnly = true)
    public MonthlyTrendResponse monthlyTrend(UUID userId, int months, String requestedThroughMonth) {
        if (months < 1 || months > 24) {
            throw new InvalidRequestException("Months must be between 1 and 24");
        }
        YearMonth throughMonth = resolveMonth(requestedThroughMonth);
        YearMonth fromMonth = throughMonth.minusMonths(months - 1L);
        Map<YearMonth, MonthlyTrendProjection> totalsByMonth = new HashMap<>();
        for (MonthlyTrendProjection row : transactionRepository.monthlyTrend(
                userId, startOfMonth(fromMonth), startOfMonth(throughMonth.plusMonths(1)))) {
            YearMonth month = YearMonth.parse(row.getMonth());
            totalsByMonth.put(month, row);
        }

        List<MonthlyTrendItem> trend = new ArrayList<>(months);
        for (int index = 0; index < months; index++) {
            YearMonth month = fromMonth.plusMonths(index);
            MonthlyTrendProjection totals = totalsByMonth.get(month);
            trend.add(new MonthlyTrendItem(
                    month,
                    totals == null ? ZERO : value(totals.getIncome()),
                    totals == null ? ZERO : value(totals.getSpending())));
        }
        return new MonthlyTrendResponse(months, fromMonth, throughMonth, trend);
    }

    private MonthlyTotalsProjection totals(UUID userId, YearMonth month) {
        return transactionRepository.summarize(
                userId, startOfMonth(month), startOfMonth(month.plusMonths(1)));
    }

    private CategorySpendingItem categoryItem(CategorySpendingProjection projection) {
        return new CategorySpendingItem(projection.getCategory(), value(projection.getAmount()));
    }

    public YearMonth resolveMonth(String value) {
        if (value == null || value.isBlank()) {
            return YearMonth.now(ZoneOffset.UTC);
        }
        try {
            return YearMonth.parse(value);
        } catch (DateTimeParseException exception) {
            throw new InvalidRequestException("Month must use the YYYY-MM format");
        }
    }

    private Instant startOfMonth(YearMonth month) {
        LocalDate firstDay = month.atDay(1);
        return firstDay.atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    private BigDecimal percentageChange(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) {
            return current.signum() == 0 ? ZERO.setScale(2) : null;
        }
        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous.abs(), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal value(BigDecimal amount) {
        return amount == null ? ZERO : amount;
    }
}
