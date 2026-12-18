package com.payflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payflow.dto.AiChatRequest;
import com.payflow.dto.DepositRequest;
import com.payflow.dto.LoginRequest;
import com.payflow.dto.RegisterRequest;
import com.payflow.dto.TransferRequest;
import com.payflow.dto.UserResponse;
import com.payflow.exception.AiServiceException;
import com.payflow.service.AuthService;
import com.payflow.service.GeminiClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AiIntegrationTest {

    private static final String JWT_TEST_SECRET = generateJwtTestSecret();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthService authService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private GeminiClient geminiClient;

    private final List<UUID> createdUserIds = new ArrayList<>();
    private String email;
    private String accessToken;

    @DynamicPropertySource
    static void setJwtSecret(DynamicPropertyRegistry registry) {
        registry.add("app.jwt.secret", () -> JWT_TEST_SECRET);
    }

    @BeforeEach
    void createAuthenticatedUser() {
        email = uniqueEmail();
        UserResponse registered =
                authService.register(new RegisterRequest("AI Test User", email, "Password123!"));
        createdUserIds.add(registered.id());
        accessToken = authService.login(new LoginRequest(email, "Password123!")).accessToken();
        when(geminiClient.generate(anyString())).thenReturn("Your spending context is ready.");
    }

    @AfterEach
    void removeTestData() {
        for (UUID userId : createdUserIds) {
            jdbcTemplate.update("DELETE FROM ai_insights WHERE user_id = ?", userId);
            jdbcTemplate.update(
                    "DELETE FROM transactions WHERE sender_id = ? OR receiver_id = ? OR initiated_by_user_id = ?",
                    userId,
                    userId,
                    userId);
        }
        for (UUID userId : createdUserIds) {
            jdbcTemplate.update("DELETE FROM wallets WHERE user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
        }
        createdUserIds.clear();
    }

    @Test
    void chatUsesOnlyAuthenticatedUsersFinancialContextAndRedactsSecrets() throws Exception {
        String otherEmail = uniqueEmail();
        UserResponse other = authService.register(
                new RegisterRequest("Other AI User", otherEmail, "Password123!"));
        createdUserIds.add(other.id());

        deposit(accessToken, "100.00");
        transfer(accessToken, otherEmail, "30.00");
        String otherToken = authService.login(new LoginRequest(otherEmail, "Password123!")).accessToken();
        deposit(otherToken, "98765.00");

        String emailInQuestion = "private@example.test";
        String jwtInQuestion = "abcdefghijklmnop.abcdefghijklmnop.abcdefghijklmnop";
        String passwordInQuestion = "Password123!";
        String question = "How am I doing? " + emailInQuestion + " password is " + passwordInQuestion
                + " token: " + jwtInQuestion;

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AiChatRequest(question, currentMonth()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Your spending context is ready."))
                .andExpect(jsonPath("$.generatedAt").isNotEmpty());

        org.mockito.ArgumentCaptor<String> prompt = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(geminiClient).generate(prompt.capture());
        assertThat(prompt.getValue())
                .contains("\"totalIncome\":100.00")
                .contains("\"totalSpending\":30.00")
                .contains("\"amount\":30.00")
                .doesNotContain(
                        "98765.00",
                        "Food and groceries",
                        email,
                        otherEmail,
                        emailInQuestion,
                        jwtInQuestion,
                        passwordInQuestion);
    }

    @Test
    void suppliesBackendCalculatedCategoryTrendsAndStatisticalOutliers() throws Exception {
        String recipientEmail = uniqueEmail();
        UserResponse recipient = authService.register(
                new RegisterRequest("Transfer Recipient", recipientEmail, "Password123!"));
        createdUserIds.add(recipient.id());
        deposit(accessToken, "200.00");

        String otherEmail = uniqueEmail();
        UserResponse otherUser = authService.register(
                new RegisterRequest("Other Trend User", otherEmail, "Password123!"));
        createdUserIds.add(otherUser.id());
        String otherToken = authService.login(new LoginRequest(otherEmail, "Password123!")).accessToken();
        deposit(otherToken, "5000.00");
        createTransfer(otherToken, recipientEmail, "1000.00", "Uber ride");

        YearMonth currentMonth = YearMonth.now(ZoneOffset.UTC);
        YearMonth previousMonth = currentMonth.minusMonths(1);
        for (int day = 10; day <= 12; day++) {
            MvcResult previousTransfer = createTransfer(accessToken, recipientEmail, "10.00", "Uber ride");
            setTransactionDate(previousTransfer, previousMonth.atDay(day));
        }
        createTransfer(accessToken, recipientEmail, "100.00", "Uber ride");

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AiChatRequest("Summarize my spending patterns.", currentMonth.toString()))))
                .andExpect(status().isOk());

        org.mockito.ArgumentCaptor<String> prompt = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(geminiClient).generate(prompt.capture());
        JsonNode context = objectMapper.readTree(prompt.getValue()).path("financialContext");
        JsonNode transportTrend = context.path("categoryTrends").get(0);
        JsonNode unusualTransaction = context.path("potentiallyUnusualTransactions").get(0);

        assertThat(transportTrend.path("category").asText()).isEqualTo("Transport");
        assertThat(transportTrend.path("currentMonthSpending").decimalValue())
                .isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(transportTrend.path("previousMonthSpending").decimalValue())
                .isEqualByComparingTo(new BigDecimal("30.00"));
        assertThat(transportTrend.path("activeMonthsInRecentThreeMonths").asLong()).isEqualTo(2);
        assertThat(transportTrend.path("transactionCountInRecentThreeMonths").asLong()).isEqualTo(4);
        assertThat(unusualTransaction.path("category").asText()).isEqualTo("Transport");
        assertThat(unusualTransaction.path("amount").decimalValue())
                .isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(unusualTransaction.path("historicalAverage").decimalValue())
                .isEqualByComparingTo(new BigDecimal("10.00"));
        assertThat(unusualTransaction.path("historicalStandardDeviation").decimalValue())
                .isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(unusualTransaction.path("historicalSampleSize").asLong()).isEqualTo(3);
        assertThat(prompt.getValue()).doesNotContain("Uber ride", "5000.00", "1000.00", otherEmail);
    }

    @Test
    void rejectsUnauthenticatedChatRequests() throws Exception {
        mockMvc.perform(post("/api/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AiChatRequest("How much did I spend?", currentMonth()))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsInvalidChatPayloads() throws Exception {
        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AiChatRequest(" ", "2026-13"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void returnsSafeProviderUnavailableError() throws Exception {
        when(geminiClient.generate(anyString()))
                .thenThrow(new AiServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE", "The AI assistant is temporarily unavailable."));

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AiChatRequest("Summarize my month.", currentMonth()))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("The AI assistant is temporarily unavailable."));
    }

    @Test
    void savesAndRetrievesMonthlyInsightsOnlyForTheOwningUser() throws Exception {
        String month = currentMonth();
        MvcResult generated = mockMvc.perform(post("/api/ai/insights/monthly")
                        .queryParam("month", month)
                        .header("Authorization", bearerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.insight").value("Your spending context is ready."))
                .andExpect(jsonPath("$.insightType").value("MONTHLY_SUMMARY"))
                .andReturn();

        JsonNode generatedInsight = objectMapper.readTree(generated.getResponse().getContentAsString());
        mockMvc.perform(get("/api/ai/insights")
                        .queryParam("month", month)
                        .header("Authorization", bearerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(generatedInsight.path("id").asText()))
                .andExpect(jsonPath("$[0].referenceMonth").value(month));

        String otherEmail = uniqueEmail();
        UserResponse other = authService.register(
                new RegisterRequest("Another AI User", otherEmail, "Password123!"));
        createdUserIds.add(other.id());
        String otherToken = authService.login(new LoginRequest(otherEmail, "Password123!")).accessToken();

        mockMvc.perform(get("/api/ai/insights")
                        .queryParam("month", month)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void doesNotPersistMonthlyInsightWhenGeminiFails() throws Exception {
        when(geminiClient.generate(anyString()))
                .thenThrow(new AiServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE", "The AI assistant is unavailable."));

        mockMvc.perform(post("/api/ai/insights/monthly")
                        .queryParam("month", currentMonth())
                        .header("Authorization", bearerToken()))
                .andExpect(status().isServiceUnavailable());

        mockMvc.perform(get("/api/ai/insights")
                        .queryParam("month", currentMonth())
                        .header("Authorization", bearerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    private void deposit(String token, String amount) throws Exception {
        mockMvc.perform(post("/api/wallet/deposits")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new DepositRequest(new BigDecimal(amount), "AI test deposit"))))
                .andExpect(status().isCreated());
    }

    private void transfer(String token, String recipientEmail, String amount) throws Exception {
        createTransfer(token, recipientEmail, amount, "Food and groceries");
    }

    private MvcResult createTransfer(String token, String recipientEmail, String amount, String description)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/transfers")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new TransferRequest(
                                recipientEmail, new BigDecimal(amount), description))))
                .andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(201);
        return result;
    }

    private void setTransactionDate(MvcResult result, LocalDate date) throws Exception {
        UUID transactionId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString())
                .path("transactionId")
                .asText());
        String timestamp = date.atTime(12, 0).atOffset(ZoneOffset.UTC).toInstant().toString();
        jdbcTemplate.update("UPDATE transactions SET created_at = ?::timestamptz WHERE id = ?", timestamp, transactionId);
    }

    private String bearerToken() {
        return "Bearer " + accessToken;
    }

    private String currentMonth() {
        return YearMonth.now(ZoneOffset.UTC).toString();
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private static String uniqueEmail() {
        return "ai-" + UUID.randomUUID() + "@example.com";
    }

    private static String generateJwtTestSecret() {
        byte[] secret = new byte[48];
        new SecureRandom().nextBytes(secret);
        return Base64.getEncoder().encodeToString(secret);
    }
}
