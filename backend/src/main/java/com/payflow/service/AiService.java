package com.payflow.service;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payflow.dto.AiChatRequest;
import com.payflow.dto.AiChatResponse;
import com.payflow.dto.AiInsightResponse;
import com.payflow.dto.FinancialContext;
import com.payflow.exception.AiServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AiService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b");
    private static final Pattern JWT_PATTERN =
            Pattern.compile("\\b[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\b");
    private static final Pattern LABELED_CREDENTIAL_PATTERN =
            Pattern.compile("(?i)\\b(password|passcode|secret|token|api[\\s_-]*key)\\b\\s*(?:is|:|=)\\s*\\S+");
    private static final Pattern BEARER_PATTERN = Pattern.compile("(?i)\\bBearer\\s+\\S+");
    private static final Pattern LIKELY_PASSWORD_PATTERN = Pattern.compile(
            "(?<!\\S)(?=\\S{8,}(?:\\s|$))(?=\\S*[A-Z])(?=\\S*[a-z])(?=\\S*\\d)\\S+");

    private final FinancialContextService financialContextService;
    private final AiInsightService insightService;
    private final AnalyticsService analyticsService;
    private final GeminiClient geminiClient;
    private final ObjectMapper objectMapper;

    public AiService(
            FinancialContextService financialContextService,
            AiInsightService insightService,
            AnalyticsService analyticsService,
            GeminiClient geminiClient,
            ObjectMapper objectMapper) {
        this.financialContextService = financialContextService;
        this.insightService = insightService;
        this.analyticsService = analyticsService;
        this.geminiClient = geminiClient;
        this.objectMapper = objectMapper;
    }

    public AiChatResponse chat(UUID userId, AiChatRequest request) {
        FinancialContext context = financialContextService.getContext(userId, request.month());
        String question = sanitizeQuestion(request.question());
        String input = serializePrompt(question, context);
        return new AiChatResponse(geminiClient.generate(input), Instant.now());
    }

    public AiInsightResponse generateMonthlyInsight(UUID userId, String requestedMonth) {
        FinancialContext context = financialContextService.getContext(userId, requestedMonth);
        String prompt = serializePrompt(
                "Create a concise monthly summary, distinguish observations from practical suggestions, "
                        + "and mention when the supplied context has no activity.",
                context);
        String insight = geminiClient.generate(prompt);
        return insightService.saveMonthlySummary(userId, context.month(), insight);
    }

    public List<AiInsightResponse> getMonthlyInsights(UUID userId, String requestedMonth) {
        YearMonth month = analyticsService.resolveMonth(requestedMonth);
        return insightService.findMonthlySummaries(userId, month);
    }

    private String serializePrompt(String question, FinancialContext context) {
        try {
            return objectMapper.writeValueAsString(new PromptInput(question, context));
        } catch (JsonProcessingException exception) {
            throw new AiServiceException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "AI_CONTEXT_ERROR",
                    "Financial context could not be prepared for the AI assistant.");
        }
    }

    private String sanitizeQuestion(String question) {
        String sanitized = JWT_PATTERN.matcher(question).replaceAll("[redacted token]");
        sanitized = EMAIL_PATTERN.matcher(sanitized).replaceAll("[redacted email]");
        sanitized = LABELED_CREDENTIAL_PATTERN.matcher(sanitized).replaceAll("$1: [redacted]");
        sanitized = BEARER_PATTERN.matcher(sanitized).replaceAll("Bearer [redacted]");
        return LIKELY_PASSWORD_PATTERN.matcher(sanitized).replaceAll("[redacted credential]");
    }

    private record PromptInput(String question, FinancialContext financialContext) {}
}
