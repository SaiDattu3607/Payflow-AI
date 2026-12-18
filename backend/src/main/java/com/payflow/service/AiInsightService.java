package com.payflow.service;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import com.payflow.dto.AiInsightResponse;
import com.payflow.entity.AiInsight;
import com.payflow.entity.InsightType;
import com.payflow.exception.UserNotFoundException;
import com.payflow.repository.AiInsightRepository;
import com.payflow.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiInsightService {

    private final AiInsightRepository insightRepository;
    private final UserRepository userRepository;

    public AiInsightService(AiInsightRepository insightRepository, UserRepository userRepository) {
        this.insightRepository = insightRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public AiInsightResponse saveMonthlySummary(UUID userId, YearMonth month, String insight) {
        var user = userRepository.findById(userId).orElseThrow(UserNotFoundException::new);
        AiInsight saved = insightRepository.saveAndFlush(
                new AiInsight(user, insight, InsightType.MONTHLY_SUMMARY, month));
        return AiInsightResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<AiInsightResponse> findMonthlySummaries(UUID userId, YearMonth month) {
        return insightRepository.findAllByUser_IdAndReferenceMonthOrderByCreatedAtDesc(userId, month).stream()
                .map(AiInsightResponse::from)
                .toList();
    }
}
