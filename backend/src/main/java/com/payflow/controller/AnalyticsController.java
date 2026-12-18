package com.payflow.controller;

import com.payflow.dto.AnalyticsSummaryResponse;
import com.payflow.dto.CategorySpendingResponse;
import com.payflow.dto.MonthlyTrendResponse;
import com.payflow.security.PayflowUserDetails;
import com.payflow.service.AnalyticsService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/summary")
    public AnalyticsSummaryResponse summary(
            @AuthenticationPrincipal PayflowUserDetails user,
            @RequestParam(required = false) String month) {
        return analyticsService.summary(user.getUserId(), month);
    }

    @GetMapping("/categories")
    public CategorySpendingResponse categories(
            @AuthenticationPrincipal PayflowUserDetails user,
            @RequestParam(required = false) String month) {
        return analyticsService.categories(user.getUserId(), month);
    }

    @GetMapping("/monthly-trend")
    public MonthlyTrendResponse monthlyTrend(
            @AuthenticationPrincipal PayflowUserDetails user,
            @RequestParam(defaultValue = "6") int months,
            @RequestParam(required = false) String throughMonth) {
        return analyticsService.monthlyTrend(user.getUserId(), months, throughMonth);
    }
}
