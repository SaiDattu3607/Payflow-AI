package com.payflow.entity;

import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

import com.payflow.util.YearMonthDateConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(
        name = "ai_insights",
        indexes = @Index(name = "idx_ai_insights_user_month", columnList = "user_id, reference_month"))
public class AiInsight {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @NotBlank
    @Column(name = "insight", nullable = false, columnDefinition = "text")
    private String insight;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "insight_type", nullable = false, length = 40)
    private InsightType insightType;

    @NotNull
    @Convert(converter = YearMonthDateConverter.class)
    @Column(name = "reference_month", nullable = false, columnDefinition = "date")
    private YearMonth referenceMonth;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AiInsight() {
    }

    public AiInsight(User user, String insight, InsightType insightType, YearMonth referenceMonth) {
        this.user = user;
        this.insight = insight;
        this.insightType = insightType;
        this.referenceMonth = referenceMonth;
    }

    @PrePersist
    private void setCreatedAt() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getInsight() {
        return insight;
    }

    public InsightType getInsightType() {
        return insightType;
    }

    public YearMonth getReferenceMonth() {
        return referenceMonth;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
