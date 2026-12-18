package com.payflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payflow.dto.DepositRequest;
import com.payflow.dto.LoginRequest;
import com.payflow.dto.LoginResponse;
import com.payflow.dto.RegisterRequest;
import com.payflow.dto.TransferRequest;
import com.payflow.dto.UserResponse;
import com.payflow.entity.Category;
import com.payflow.entity.User;
import com.payflow.repository.CategoryRepository;
import com.payflow.repository.UserRepository;
import com.payflow.service.AuthService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class TransactionAnalyticsIntegrationTest {

    private static final String JWT_TEST_SECRET = generateJwtTestSecret();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final List<UUID> createdUserIds = new ArrayList<>();
    private User user;
    private String accessToken;

    @DynamicPropertySource
    static void setJwtSecret(DynamicPropertyRegistry registry) {
        registry.add("app.jwt.secret", () -> JWT_TEST_SECRET);
    }

    @BeforeEach
    void createUser() {
        String email = uniqueEmail();
        UserResponse registered = authService.register(new RegisterRequest("History User", email, "Password123!"));
        user = userRepository.findById(registered.id()).orElseThrow();
        createdUserIds.add(user.getId());
        accessToken = login(email);
    }

    @Test
    void listsDatabaseCategoriesForTransactionFilters() throws Exception {
        JsonNode categories = getJson("/api/categories", accessToken);

        assertThat(categories.isArray()).isTrue();
        assertThat(categories.size()).isEqualTo(11);
        assertThat(categories.findValuesAsText("name")).contains("Food", "Income");
        assertThat(categories.get(0).path("id").asLong()).isPositive();
    }

    @AfterEach
    void removeTestTransactionsAndUsers() {
        for (UUID userId : createdUserIds) {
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
    void filtersTransactionsByAuthenticatedUserSearchTypeAndStatus() throws Exception {
        String recipientEmail = uniqueEmail();
        User recipient = createUser(recipientEmail);
        deposit(user, "100.00", "Dinner payment");
        transfer(user, recipient, "25.00", "Dinner transfer");
        deposit(recipient, "40.00", "Recipient private deposit");

        JsonNode filtered = getJson(
                "/api/transactions?search=dinner&type=TRANSFER&status=COMPLETED&page=0&size=10",
                accessToken);

        assertThat(filtered.path("totalElements").asLong()).isEqualTo(1);
        assertThat(filtered.path("content").get(0).path("description").asText()).isEqualTo("Dinner transfer");
        assertThat(filtered.path("content").get(0).path("direction").asText()).isEqualTo("OUTGOING");

        String recipientToken = login(recipientEmail);
        JsonNode recipientHistory = getJson("/api/transactions", recipientToken);
        assertThat(recipientHistory.path("totalElements").asLong()).isEqualTo(2);
    }

    @Test
    void filtersTransactionsByInclusiveUtcDateRange() throws Exception {
        MvcResult oldDeposit = deposit(user, "10.00", "Older deposit");
        YearMonth previousMonth = YearMonth.now(ZoneOffset.UTC).minusMonths(1);
        setTransactionDate(oldDeposit, previousMonth.atDay(10));

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        deposit(user, "20.00", "Today deposit");
        JsonNode todaysHistory = getJson(
                "/api/transactions?from=" + today + "&to=" + today,
                accessToken);
        JsonNode noFutureHistory = getJson(
                "/api/transactions?from=" + today.plusDays(1) + "&to=" + today.plusDays(1),
                accessToken);

        assertThat(todaysHistory.path("totalElements").asLong()).isEqualTo(1);
        assertThat(todaysHistory.path("content").get(0).path("description").asText()).isEqualTo("Today deposit");
        assertThat(noFutureHistory.path("totalElements").asLong()).isZero();
    }

    @Test
    void paginatesTransactionsAndFiltersByCategory() throws Exception {
        Category income = categoryRepository.findByNameIgnoreCase("Income").orElseThrow();
        deposit(user, "10.00", "First");
        deposit(user, "20.00", "Second");
        deposit(user, "30.00", "Third");

        JsonNode firstPage = getJson("/api/transactions?page=0&size=2&categoryId=" + income.getId(), accessToken);
        JsonNode secondPage = getJson("/api/transactions?page=1&size=2&categoryId=" + income.getId(), accessToken);

        assertThat(firstPage.path("content").size()).isEqualTo(2);
        assertThat(firstPage.path("totalElements").asLong()).isEqualTo(3);
        assertThat(firstPage.path("totalPages").asInt()).isEqualTo(2);
        assertThat(firstPage.path("last").asBoolean()).isFalse();
        assertThat(secondPage.path("content").size()).isEqualTo(1);
        assertThat(secondPage.path("last").asBoolean()).isTrue();
    }

    @Test
    void onlySenderOrReceiverCanReadIndividualTransaction() throws Exception {
        String recipientEmail = uniqueEmail();
        User recipient = createUser(recipientEmail);
        deposit(user, "50.00", "Funding");
        MvcResult transfer = transfer(user, recipient, "15.00", "Shared transaction");
        String transactionId = responseJson(transfer).path("transactionId").asText();

        JsonNode senderView = getJson("/api/transactions/" + transactionId, accessToken);
        JsonNode recipientView = getJson("/api/transactions/" + transactionId, login(recipientEmail));
        User stranger = createUser(uniqueEmail());
        MvcResult hidden = getResult("/api/transactions/" + transactionId, login(stranger.getEmail()));

        assertThat(senderView.path("direction").asText()).isEqualTo("OUTGOING");
        assertThat(senderView.path("receiver").path("email").asText()).isEqualTo(recipientEmail);
        assertThat(recipientView.path("direction").asText()).isEqualTo("INCOMING");
        assertThat(hidden.getResponse().getStatus()).isEqualTo(404);
        assertThat(hidden.getResponse().getContentAsString()).contains("TRANSACTION_NOT_FOUND");
    }

    @Test
    void exportsOnlyFilteredUserTransactionsAndNeutralizesSpreadsheetFormulas() throws Exception {
        deposit(user, "10.00", "=HYPERLINK(\"https://example.invalid\")");
        String otherEmail = uniqueEmail();
        User otherUser = createUser(otherEmail);
        deposit(otherUser, "25.00", "Other user's deposit");

        MvcResult pending = mockMvc.perform(get("/api/transactions/export")
                        .param("search", "HYPERLINK")
                        .header("Authorization", bearerToken(accessToken)))
                .andExpect(request().asyncStarted())
                .andReturn();
        MvcResult exported = mockMvc.perform(asyncDispatch(pending))
                .andReturn();
        String csv = exported.getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(exported.getResponse().getStatus()).isEqualTo(200);
        assertThat(exported.getResponse().getContentType()).startsWith("text/csv");
        assertThat(exported.getResponse().getHeader("Content-Disposition"))
                .contains("attachment")
                .contains("transactions.csv");
        assertThat(csv).contains("Transaction ID,Date,Type,Direction,Description,Category,Amount,Status");
        assertThat(csv).contains("'=HYPERLINK(\"\"https://example.invalid\"\")");
        assertThat(csv).doesNotContain(otherEmail, "Other user's deposit");
    }

    @Test
    void calculatesMonthlyTotalsComparisonCategorySpendingAndTrendFromDatabase() throws Exception {
        String recipientEmail = uniqueEmail();
        User recipient = createUser(recipientEmail);
        YearMonth currentMonth = YearMonth.now(ZoneOffset.UTC);
        YearMonth previousMonth = currentMonth.minusMonths(1);

        MvcResult previousDeposit = deposit(user, "50.00", "Previous income");
        setTransactionDate(previousDeposit, previousMonth.atDay(10));
        MvcResult previousTransfer = transfer(user, recipient, "10.00", "Previous spending");
        setTransactionDate(previousTransfer, previousMonth.atDay(11));

        deposit(user, "100.00", "Current income");
        Category food = categoryRepository.findByNameIgnoreCase("Food").orElseThrow();
        transfer(user, recipient, "30.00", "Current spending", food.getId());

        deposit(recipient, "20.00", "Recipient income");
        transfer(recipient, user, "5.00", "Incoming transfer");

        JsonNode summary = getJson("/api/analytics/summary?month=" + currentMonth, accessToken);
        JsonNode categories = getJson("/api/analytics/categories?month=" + currentMonth, accessToken);
        JsonNode trend = getJson("/api/analytics/monthly-trend?months=3", accessToken);
        JsonNode previousMonthTrend = getJson(
                "/api/analytics/monthly-trend?months=3&throughMonth=" + previousMonth,
                accessToken);

        assertThat(summary.path("totalIncome").decimalValue()).isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(summary.path("totalSpending").decimalValue()).isEqualByComparingTo(new BigDecimal("30.00"));
        assertThat(summary.path("netAmount").decimalValue()).isEqualByComparingTo(new BigDecimal("70.00"));
        assertThat(summary.path("transactionCount").asLong()).isEqualTo(3);
        assertThat(summary.path("previousIncome").decimalValue()).isEqualByComparingTo(new BigDecimal("50.00"));
        assertThat(summary.path("previousSpending").decimalValue()).isEqualByComparingTo(new BigDecimal("10.00"));
        assertThat(summary.path("incomeChangePercent").decimalValue()).isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(summary.path("spendingChangePercent").decimalValue()).isEqualByComparingTo(new BigDecimal("200.00"));
        assertThat(summary.path("netChangePercent").decimalValue()).isEqualByComparingTo(new BigDecimal("75.00"));
        assertThat(categories.path("categories").get(0).path("category").asText()).isEqualTo("Food");
        assertThat(categories.path("categories").get(0).path("amount").decimalValue())
                .isEqualByComparingTo(new BigDecimal("30.00"));
        assertThat(trend.path("trend").size()).isEqualTo(3);
        assertThat(trend.path("trend").get(1).path("month").asText()).isEqualTo(previousMonth.toString());
        assertThat(trend.path("trend").get(1).path("income").decimalValue())
                .isEqualByComparingTo(new BigDecimal("50.00"));
        assertThat(trend.path("trend").get(1).path("spending").decimalValue())
                .isEqualByComparingTo(new BigDecimal("10.00"));
        assertThat(trend.path("trend").get(2).path("month").asText()).isEqualTo(currentMonth.toString());
        assertThat(trend.path("trend").get(2).path("income").decimalValue())
                .isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(trend.path("trend").get(2).path("spending").decimalValue())
                .isEqualByComparingTo(new BigDecimal("30.00"));
        assertThat(previousMonthTrend.path("throughMonth").asText()).isEqualTo(previousMonth.toString());
        assertThat(previousMonthTrend.path("trend").get(2).path("month").asText())
                .isEqualTo(previousMonth.toString());
        assertThat(previousMonthTrend.path("trend").get(2).path("income").decimalValue())
                .isEqualByComparingTo(new BigDecimal("50.00"));
    }

    @Test
    void anotherUserCannotSeeTransactionsOrAnalytics() throws Exception {
        deposit(user, "50.00", "Private user deposit");
        User otherUser = createUser(uniqueEmail());
        String otherToken = login(otherUser.getEmail());

        JsonNode history = getJson("/api/transactions", otherToken);
        JsonNode summary = getJson("/api/analytics/summary", otherToken);
        JsonNode categories = getJson("/api/analytics/categories", otherToken);

        assertThat(history.path("totalElements").asLong()).isZero();
        assertThat(summary.path("totalIncome").decimalValue()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(summary.path("totalSpending").decimalValue()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(categories.path("categories").isEmpty()).isTrue();
    }

    @Test
    void rejectsInvalidDateRangesAndInvalidAnalyticsMonths() throws Exception {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        MvcResult invalidRange =
                getResult("/api/transactions?from=" + today.plusDays(1) + "&to=" + today, accessToken);
        MvcResult invalidMonth = getResult("/api/analytics/summary?month=December-2026", accessToken);
        MvcResult invalidTrend = getResult("/api/analytics/monthly-trend?months=25", accessToken);

        assertThat(invalidRange.getResponse().getStatus()).isEqualTo(400);
        assertThat(invalidMonth.getResponse().getStatus()).isEqualTo(400);
        assertThat(invalidTrend.getResponse().getStatus()).isEqualTo(400);
    }

    private MvcResult deposit(User account, String amount, String description) throws Exception {
        return mockMvc.perform(post("/api/wallet/deposits")
                        .header("Authorization", bearerToken(login(account.getEmail())))
                        .header("Idempotency-Key", uniqueKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new DepositRequest(new BigDecimal(amount), description))))
                .andReturn();
    }

    private MvcResult transfer(User sender, User receiver, String amount, String description) throws Exception {
        return transfer(sender, receiver, amount, description, null);
    }

    private MvcResult transfer(User sender, User receiver, String amount, String description, Long categoryId)
            throws Exception {
        return mockMvc.perform(post("/api/transfers")
                        .header("Authorization", bearerToken(login(sender.getEmail())))
                        .header("Idempotency-Key", uniqueKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new TransferRequest(
                                receiver.getEmail(), new BigDecimal(amount), description, categoryId))))
                .andReturn();
    }

    private User createUser(String email) {
        UserResponse registered = authService.register(new RegisterRequest("Other User", email, "Password123!"));
        createdUserIds.add(registered.id());
        return userRepository.findById(registered.id()).orElseThrow();
    }

    private String login(String email) {
        LoginResponse response = authService.login(new LoginRequest(email, "Password123!"));
        return response.accessToken();
    }

    private JsonNode getJson(String path, String token) throws Exception {
        MvcResult result = getResult(path, token);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        return responseJson(result);
    }

    private MvcResult getResult(String path, String token) throws Exception {
        return mockMvc.perform(get(path).header("Authorization", bearerToken(token))).andReturn();
    }

    private void setTransactionDate(MvcResult result, LocalDate date) throws Exception {
        UUID transactionId = UUID.fromString(responseJson(result).path("transactionId").asText());
        String timestamp = date.atTime(12, 0).atOffset(ZoneOffset.UTC).toInstant().toString();
        jdbcTemplate.update("UPDATE transactions SET created_at = ?::timestamptz WHERE id = ?", timestamp, transactionId);
    }

    private JsonNode responseJson(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private String bearerToken(String token) {
        return "Bearer " + token;
    }

    private static String uniqueEmail() {
        return "analytics-" + UUID.randomUUID() + "@example.com";
    }

    private static String uniqueKey() {
        return UUID.randomUUID().toString();
    }

    private static String generateJwtTestSecret() {
        byte[] secret = new byte[48];
        new SecureRandom().nextBytes(secret);
        return Base64.getEncoder().encodeToString(secret);
    }
}
