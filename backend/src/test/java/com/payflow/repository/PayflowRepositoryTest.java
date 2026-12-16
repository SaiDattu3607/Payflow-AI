package com.payflow.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.YearMonth;

import com.payflow.entity.AiInsight;
import com.payflow.entity.Budget;
import com.payflow.entity.InsightType;
import com.payflow.entity.TransactionStatus;
import com.payflow.entity.TransactionType;
import com.payflow.entity.User;
import com.payflow.entity.Wallet;
import com.payflow.entity.WalletTransaction;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PayflowRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletTransactionRepository transactionRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private BudgetRepository budgetRepository;

    @Autowired
    private AiInsightRepository aiInsightRepository;

    @Test
    void persistsAllDomainRecordsAndNormalizesUserEmail() {
        User user = userRepository.saveAndFlush(
                new User("Test User", "  TEST@EXAMPLE.COM ", new BCryptPasswordEncoder().encode("test-password")));
        User recipient = userRepository.saveAndFlush(
                new User("Recipient", "recipient@example.com", new BCryptPasswordEncoder().encode("test-password")));

        assertThat(user.getEmail()).isEqualTo("test@example.com");
        assertThat(user.getPasswordHash()).startsWith("$2");

        Wallet wallet = walletRepository.saveAndFlush(new Wallet(user, new BigDecimal("1250.00")));
        assertThat(walletRepository.findByUser_Id(user.getId()))
                .get()
                .extracting(Wallet::getBalance)
                .isEqualTo(new BigDecimal("1250.00"));

        var income = categoryRepository.findByNameIgnoreCase("Income").orElseThrow();
        var groceries = categoryRepository.findByNameIgnoreCase("Groceries").orElseThrow();
        WalletTransaction deposit = transactionRepository.saveAndFlush(new WalletTransaction(
                null,
                user,
                new BigDecimal("500.00"),
                TransactionType.DEPOSIT,
                TransactionStatus.COMPLETED,
                income,
                "Simulated deposit",
                user,
                "deposit-key"));
        assertThat(transactionRepository.findByInitiatedBy_IdAndIdempotencyKey(user.getId(), "deposit-key"))
                .get()
                .extracting(WalletTransaction::getReceiver)
                .isEqualTo(user);
        assertThat(deposit.getSender()).isNull();

        WalletTransaction transfer = transactionRepository.saveAndFlush(new WalletTransaction(
                user,
                recipient,
                new BigDecimal("125.00"),
                TransactionType.TRANSFER,
                TransactionStatus.COMPLETED,
                groceries,
                "Groceries",
                user,
                "transfer-key"));
        assertThat(transactionRepository.findByInitiatedBy_IdAndIdempotencyKey(user.getId(), "transfer-key"))
                .get()
                .extracting(WalletTransaction::getReceiver)
                .isEqualTo(recipient);
        assertThat(transfer.getSender()).isEqualTo(user);

        YearMonth month = YearMonth.of(2026, 12);
        budgetRepository.saveAndFlush(new Budget(user, groceries, month, new BigDecimal("2500.00")));
        assertThat(budgetRepository.findByUser_IdAndCategory_IdAndMonth(user.getId(), groceries.getId(), month))
                .isPresent();

        AiInsight insight = aiInsightRepository.saveAndFlush(new AiInsight(
                user, "Your spending summary is ready.", InsightType.MONTHLY_SUMMARY, month));
        assertThat(aiInsightRepository.findAllByUser_IdAndReferenceMonthOrderByCreatedAtDesc(user.getId(), month))
                .extracting(AiInsight::getId)
                .contains(insight.getId());

        assertThat(userRepository.findByEmailIgnoreCase("TEST@example.com")).contains(user);
        assertThat(recipient.getId()).isNotNull();
    }

    @Test
    void enforcesIdempotencyKeyUniquenessPerInitiatingUser() {
        User user = userRepository.saveAndFlush(
                new User("Test User", "test@example.com", new BCryptPasswordEncoder().encode("test-password")));
        var income = categoryRepository.findByNameIgnoreCase("Income").orElseThrow();

        WalletTransaction first = new WalletTransaction(
                null,
                user,
                new BigDecimal("10.00"),
                TransactionType.DEPOSIT,
                TransactionStatus.COMPLETED,
                income,
                null,
                user,
                "same-key");
        transactionRepository.saveAndFlush(first);

        WalletTransaction duplicate = new WalletTransaction(
                null,
                user,
                new BigDecimal("10.00"),
                TransactionType.DEPOSIT,
                TransactionStatus.COMPLETED,
                income,
                null,
                user,
                "same-key");
        assertThatThrownBy(() -> transactionRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
