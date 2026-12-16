package com.payflow.repository;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import com.payflow.entity.AiInsight;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiInsightRepository extends JpaRepository<AiInsight, UUID> {

    List<AiInsight> findAllByUser_IdAndReferenceMonthOrderByCreatedAtDesc(
            UUID userId, YearMonth referenceMonth);
}
