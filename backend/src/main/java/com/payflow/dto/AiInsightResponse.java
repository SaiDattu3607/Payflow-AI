package com.payflow.dto;

import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

import com.payflow.entity.AiInsight;
import com.payflow.entity.InsightType;

public record AiInsightResponse(
        UUID id,
        String insight,
        InsightType insightType,
        YearMonth referenceMonth,
        Instant createdAt) {

    public static AiInsightResponse from(AiInsight insight) {
        return new AiInsightResponse(
                insight.getId(),
                insight.getInsight(),
                insight.getInsightType(),
                insight.getReferenceMonth(),
                insight.getCreatedAt());
    }
}
