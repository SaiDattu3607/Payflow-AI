package com.payflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payflow.dto.DepositRequest;
import com.payflow.dto.LoginRequest;
import com.payflow.dto.RegisterRequest;
import com.payflow.dto.TransferRequest;
import com.payflow.dto.UserResponse;
import com.payflow.entity.User;
import com.payflow.entity.WalletTransaction;
import com.payflow.exception.WalletNotFoundException;
import com.payflow.repository.UserRepository;
import com.payflow.repository.WalletRepository;
import com.payflow.repository.WalletTransactionRepository;
import com.payflow.service.AuthService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class WalletIntegrationTest {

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
    private WalletRepository walletRepository;

    @MockitoSpyBean
    private WalletTransactionRepository transactionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final List<UUID> createdUserIds = new ArrayList<>();
    private User sender;
    private String accessToken;

    @DynamicPropertySource
    static void setJwtSecret(DynamicPropertyRegistry registry) {
        registry.add("app.jwt.secret", () -> JWT_TEST_SECRET);
    }

    @BeforeEach
    void createSender() {
        String email = uniqueEmail();
        UserResponse registered = authService.register(new RegisterRequest("Wallet Sender", email, "Password123!"));
        sender = userRepository.findById(registered.id()).orElseThrow();
        createdUserIds.add(sender.getId());
        accessToken = authService.login(new LoginRequest(email, "Password123!")).accessToken();
    }

    @AfterEach
    void removeTestUsersAndTransactions() {
        reset(transactionRepository);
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
    void returnsOnlyAuthenticatedUsersWallet() throws Exception {
        mockMvc.perform(get("/api/wallet").header("Authorization", bearerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletId").isNotEmpty())
                .andExpect(jsonPath("$.balance").value(0))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void depositsAndPersistsOneCompletedTransaction() throws Exception {
        mockMvc.perform(post("/api/wallet/deposits")
                        .header("Authorization", bearerToken())
                        .header("Idempotency-Key", uniqueKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new DepositRequest(new BigDecimal("1000.00"), "Demo deposit"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("DEPOSIT"))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.sender").doesNotExist())
                .andExpect(jsonPath("$.receiver").value(sender.getEmail()))
                .andExpect(jsonPath("$.amount").value(1000.00));

        assertBalance(sender, "1000.00");
        assertThat(transactionRepository.countByInitiatedBy_Id(sender.getId())).isEqualTo(1);
    }

    @Test
    void transfersAtomicallyAndUpdatesBothBalances() throws Exception {
        User recipient = createUser();
        deposit("1000.00", uniqueKey());

        MvcResult result = transfer(recipient, "250.00", uniqueKey());

        assertThat(result.getResponse().getStatus()).isEqualTo(201);
        assertBalance(sender, "750.00");
        assertBalance(recipient, "250.00");
        assertThat(transactionRepository.countByInitiatedBy_Id(sender.getId())).isEqualTo(2);
    }

    @Test
    void categorizesDepositsAndCommonOutgoingTransfers() throws Exception {
        User recipient = createUser();
        MvcResult depositResult = deposit("100.00", uniqueKey());
        MvcResult transferResult = transfer(recipient, "25.00", uniqueKey(), "Uber ride");

        assertThat(transactionCategory(depositResult)).isEqualTo("Income");
        assertThat(transactionCategory(transferResult)).isEqualTo("Transport");
    }

    @Test
    void completesTransferWithOtherCategoryForAnAmbiguousDescription() throws Exception {
        User recipient = createUser();
        deposit("100.00", uniqueKey());

        MvcResult result = transfer(recipient, "25.00", uniqueKey(), "Unrecognized charge at kiosk 491");

        assertThat(result.getResponse().getStatus()).isEqualTo(201);
        assertThat(transactionCategory(result)).isEqualTo("Other");
        assertBalance(sender, "75.00");
        assertBalance(recipient, "25.00");
    }

    @Test
    void rejectsTransferWhenBalanceIsInsufficientWithoutChangingEitherWallet() throws Exception {
        User recipient = createUser();

        MvcResult result = transfer(recipient, "1.00", uniqueKey());

        assertThat(result.getResponse().getStatus()).isEqualTo(409);
        assertThat(result.getResponse().getContentAsString()).contains("INSUFFICIENT_FUNDS");
        assertBalance(sender, "0.00");
        assertBalance(recipient, "0.00");
        assertThat(transactionRepository.countByInitiatedBy_Id(sender.getId())).isZero();
    }

    @Test
    void rejectsSelfTransfer() throws Exception {
        MvcResult result = transfer(sender, "1.00", uniqueKey());

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(result.getResponse().getContentAsString()).contains("SELF_TRANSFER");
        assertBalance(sender, "0.00");
    }

    @Test
    void rejectsNonexistentRecipient() throws Exception {
        MvcResult result = transfer("absent-" + uniqueEmail(), "1.00", uniqueKey());

        assertThat(result.getResponse().getStatus()).isEqualTo(404);
        assertThat(result.getResponse().getContentAsString()).contains("RECIPIENT_NOT_FOUND");
    }

    @Test
    void rejectsNegativeAmounts() throws Exception {
        MvcResult result = deposit("-1.00", uniqueKey());

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(result.getResponse().getContentAsString()).contains("INVALID_REQUEST");
        assertBalance(sender, "0.00");
    }

    @Test
    void rejectsNegativeTransferAmounts() throws Exception {
        User recipient = createUser();
        MvcResult result = transfer(recipient, "-1.00", uniqueKey());

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(result.getResponse().getContentAsString()).contains("INVALID_REQUEST");
        assertBalance(sender, "0.00");
        assertBalance(recipient, "0.00");
    }

    @Test
    void rejectsZeroAmounts() throws Exception {
        MvcResult result = deposit("0.00", uniqueKey());

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(result.getResponse().getContentAsString()).contains("INVALID_REQUEST");
        assertBalance(sender, "0.00");
    }

    @Test
    void rejectsAmountsWithMoreThanTwoDecimalPlaces() throws Exception {
        MvcResult result = deposit("10.001", uniqueKey());

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertBalance(sender, "0.00");
    }

    @Test
    void requiresAnIdempotencyKeyForDeposits() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/wallet/deposits")
                        .header("Authorization", bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new DepositRequest(new BigDecimal("10.00"), "Test deposit"))))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(result.getResponse().getContentAsString()).contains("INVALID_REQUEST");
        assertBalance(sender, "0.00");
    }

    @Test
    void replaysRepeatedDepositWithoutCreditingTwice() throws Exception {
        String key = uniqueKey();
        MvcResult first = deposit("100.00", key);
        MvcResult retry = deposit("100.00", key);

        assertThat(first.getResponse().getStatus()).isEqualTo(201);
        assertThat(retry.getResponse().getStatus()).isEqualTo(200);
        assertThat(jsonPathValue(first)).isEqualTo(jsonPathValue(retry));
        assertBalance(sender, "100.00");
        assertThat(transactionRepository.countByInitiatedBy_Id(sender.getId())).isEqualTo(1);
    }

    @Test
    void serializesConcurrentRequestsWithTheSameIdempotencyKey() throws Exception {
        String key = uniqueKey();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = executor.submit(() -> concurrentDeposit(key, ready, start));
            Future<Integer> second = executor.submit(() -> concurrentDeposit(key, ready, start));
            ready.await();
            start.countDown();

            List<Integer> statuses = List.of(first.get(), second.get());
            assertThat(statuses).containsExactlyInAnyOrder(200, 201);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        assertBalance(sender, "100.00");
        assertThat(transactionRepository.countByInitiatedBy_Id(sender.getId())).isEqualTo(1);
    }

    @Test
    void conflictsWhenIdempotencyKeyIsReusedWithDifferentAmount() throws Exception {
        String key = uniqueKey();
        assertThat(deposit("100.00", key).getResponse().getStatus()).isEqualTo(201);

        MvcResult result = deposit("101.00", key);

        assertThat(result.getResponse().getStatus()).isEqualTo(409);
        assertThat(result.getResponse().getContentAsString()).contains("IDEMPOTENCY_CONFLICT");
        assertBalance(sender, "100.00");
        assertThat(transactionRepository.countByInitiatedBy_Id(sender.getId())).isEqualTo(1);
    }

    @Test
    void conflictsWhenTransferIdempotencyKeyIsReusedWithDifferentRecipient() throws Exception {
        User firstRecipient = createUser();
        User secondRecipient = createUser();
        deposit("100.00", uniqueKey());
        String key = uniqueKey();

        assertThat(transfer(firstRecipient, "25.00", key).getResponse().getStatus()).isEqualTo(201);
        MvcResult retry = transfer(secondRecipient, "25.00", key);

        assertThat(retry.getResponse().getStatus()).isEqualTo(409);
        assertThat(retry.getResponse().getContentAsString()).contains("IDEMPOTENCY_CONFLICT");
        assertBalance(sender, "75.00");
        assertBalance(firstRecipient, "25.00");
        assertBalance(secondRecipient, "0.00");
        assertThat(transactionRepository.countByInitiatedBy_Id(sender.getId())).isEqualTo(2);
    }

    @Test
    void replaysRepeatedTransferWithoutDebitingOrCreditingTwice() throws Exception {
        User recipient = createUser();
        deposit("100.00", uniqueKey());
        String key = uniqueKey();

        MvcResult first = transfer(recipient, "25.00", key);
        MvcResult retry = transfer(recipient, "25.00", key);

        assertThat(first.getResponse().getStatus()).isEqualTo(201);
        assertThat(retry.getResponse().getStatus()).isEqualTo(200);
        assertThat(jsonPathValue(first)).isEqualTo(jsonPathValue(retry));
        assertBalance(sender, "75.00");
        assertBalance(recipient, "25.00");
        assertThat(transactionRepository.countByInitiatedBy_Id(sender.getId())).isEqualTo(2);
    }

    @Test
    void rollsBackBothWalletUpdatesWhenTransactionInsertFails() throws Exception {
        User recipient = createUser();
        deposit("500.00", uniqueKey());
        doThrow(new DataIntegrityViolationException("simulated transaction insert failure"))
                .when(transactionRepository)
                .saveAndFlush(any(WalletTransaction.class));

        try {
            MvcResult result = transfer(recipient, "125.00", uniqueKey());

            assertThat(result.getResponse().getStatus()).isEqualTo(500);
            assertThat(result.getResponse().getContentAsString()).contains("DATABASE_ERROR");
        } finally {
            reset(transactionRepository);
        }

        assertBalance(sender, "500.00");
        assertBalance(recipient, "0.00");
        assertThat(transactionRepository.countByInitiatedBy_Id(sender.getId())).isEqualTo(1);
    }

    @Test
    void serializesConcurrentTransfersToPreventOverspending() throws Exception {
        User firstRecipient = createUser();
        User secondRecipient = createUser();
        deposit("100.00", uniqueKey());

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = executor.submit(() -> concurrentTransfer(firstRecipient, ready, start));
            Future<Integer> second = executor.submit(() -> concurrentTransfer(secondRecipient, ready, start));
            ready.await();
            start.countDown();

            List<Integer> statuses = List.of(first.get(), second.get());
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        BigDecimal senderBalance = balance(sender);
        BigDecimal recipientsBalance = balance(firstRecipient).add(balance(secondRecipient));
        assertThat(senderBalance).isEqualByComparingTo("20.00");
        assertThat(recipientsBalance).isEqualByComparingTo("80.00");
        assertThat(transactionRepository.countByInitiatedBy_Id(sender.getId())).isEqualTo(2);
    }

    private int concurrentTransfer(User recipient, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        start.await();
        return transfer(recipient, "80.00", uniqueKey()).getResponse().getStatus();
    }

    private int concurrentDeposit(String key, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        start.await();
        return deposit("100.00", key).getResponse().getStatus();
    }

    private MvcResult deposit(String amount, String key) throws Exception {
        return mockMvc.perform(post("/api/wallet/deposits")
                        .header("Authorization", bearerToken())
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new DepositRequest(new BigDecimal(amount), "Test deposit"))))
                .andReturn();
    }

    private MvcResult transfer(User recipient, String amount, String key) throws Exception {
        return transfer(recipient.getEmail(), amount, key, "Test transfer");
    }

    private MvcResult transfer(User recipient, String amount, String key, String description) throws Exception {
        return transfer(recipient.getEmail(), amount, key, description);
    }

    private MvcResult transfer(String recipientEmail, String amount, String key) throws Exception {
        return transfer(recipientEmail, amount, key, "Test transfer");
    }

    private MvcResult transfer(String recipientEmail, String amount, String key, String description) throws Exception {
        return mockMvc.perform(post("/api/transfers")
                        .header("Authorization", bearerToken())
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new TransferRequest(
                                recipientEmail, new BigDecimal(amount), description))))
                .andReturn();
    }

    private String transactionCategory(MvcResult transactionResult) throws Exception {
        String transactionId = objectMapper.readTree(transactionResult.getResponse().getContentAsString())
                .path("transactionId")
                .asText();
        MvcResult detail = mockMvc.perform(get("/api/transactions/" + transactionId)
                        .header("Authorization", bearerToken()))
                .andReturn();
        assertThat(detail.getResponse().getStatus()).isEqualTo(200);
        return objectMapper.readTree(detail.getResponse().getContentAsString())
                .path("category")
                .asText();
    }

    private User createUser() {
        String email = uniqueEmail();
        UserResponse registered =
                authService.register(new RegisterRequest("Wallet Recipient", email, "Password123!"));
        createdUserIds.add(registered.id());
        return userRepository.findById(registered.id()).orElseThrow();
    }

    private BigDecimal balance(User user) {
        return walletRepository.findByUser_Id(user.getId())
                .orElseThrow(WalletNotFoundException::new)
                .getBalance();
    }

    private void assertBalance(User user, String expected) {
        assertThat(balance(user)).isEqualByComparingTo(expected);
    }

    private String bearerToken() {
        return "Bearer " + accessToken;
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private String jsonPathValue(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("transactionId")
                .asText();
    }

    private static String uniqueEmail() {
        return "wallet-" + UUID.randomUUID() + "@example.com";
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
