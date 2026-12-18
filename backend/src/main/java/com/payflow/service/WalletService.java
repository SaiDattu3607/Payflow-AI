package com.payflow.service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.payflow.dto.DepositRequest;
import com.payflow.dto.TransactionResponse;
import com.payflow.dto.TransferRequest;
import com.payflow.dto.WalletResponse;
import com.payflow.entity.Category;
import com.payflow.entity.TransactionStatus;
import com.payflow.entity.TransactionType;
import com.payflow.entity.User;
import com.payflow.entity.Wallet;
import com.payflow.entity.WalletTransaction;
import com.payflow.exception.CategoryNotFoundException;
import com.payflow.exception.IdempotencyConflictException;
import com.payflow.exception.InsufficientFundsException;
import com.payflow.exception.InvalidRequestException;
import com.payflow.exception.RecipientNotFoundException;
import com.payflow.exception.SelfTransferException;
import com.payflow.exception.WalletNotFoundException;
import com.payflow.repository.CategoryRepository;
import com.payflow.repository.UserRepository;
import com.payflow.repository.WalletRepository;
import com.payflow.repository.WalletTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WalletService {

    private static final String INCOME_CATEGORY = "Income";

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;

    public WalletService(
            WalletRepository walletRepository,
            WalletTransactionRepository transactionRepository,
            UserRepository userRepository,
            CategoryRepository categoryRepository) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public WalletResponse getWallet(UUID userId) {
        return walletRepository.findByUser_Id(userId)
                .map(WalletResponse::from)
                .orElseThrow(WalletNotFoundException::new);
    }

    @Transactional
    public IdempotentTransactionResult deposit(UUID userId, DepositRequest request, String idempotencyKey) {
        String key = validateIdempotencyKey(idempotencyKey);
        String description = normalizeDescription(request.description());
        validateAmount(request.amount());

        var existing = transactionRepository.findByInitiatedBy_IdAndIdempotencyKey(userId, key);
        if (existing.isPresent()) {
            Long existingCategoryId = existing.get().getCategory() == null
                    ? null
                    : existing.get().getCategory().getId();
            return replayOrConflict(
                    existing.get(),
                    TransactionType.DEPOSIT,
                    null,
                    userId,
                    existingCategoryId,
                    request.amount(),
                    description);
        }

        Wallet wallet = lockWallets(List.of(userId)).get(userId);
        if (wallet == null) {
            throw new WalletNotFoundException();
        }

        existing = transactionRepository.findByInitiatedBy_IdAndIdempotencyKey(userId, key);
        if (existing.isPresent()) {
            Long existingCategoryId = existing.get().getCategory() == null
                    ? null
                    : existing.get().getCategory().getId();
            return replayOrConflict(
                    existing.get(),
                    TransactionType.DEPOSIT,
                    null,
                    userId,
                    existingCategoryId,
                    request.amount(),
                    description);
        }

        Category incomeCategory = categoryRepository.findByNameIgnoreCase(INCOME_CATEGORY)
                .orElseThrow(() -> new IllegalStateException("Income category is missing from the database"));
        wallet.setBalance(wallet.getBalance().add(request.amount()));
        walletRepository.saveAndFlush(wallet);

        User user = wallet.getUser();
        WalletTransaction transaction = transactionRepository.saveAndFlush(new WalletTransaction(
                null,
                user,
                request.amount(),
                TransactionType.DEPOSIT,
                TransactionStatus.COMPLETED,
                incomeCategory,
                description,
                user,
                key));
        return new IdempotentTransactionResult(TransactionResponse.from(transaction), false);
    }

    @Transactional
    public IdempotentTransactionResult transfer(
            UUID senderId, TransferRequest request, String idempotencyKey) {
        return transferInternal(senderId, request, idempotencyKey, null, false);
    }

    @Transactional
    public IdempotentTransactionResult transfer(
            UUID senderId,
            TransferRequest request,
            String idempotencyKey,
            String automaticCategoryName,
            boolean automaticCategory) {
        return transferInternal(senderId, request, idempotencyKey, automaticCategoryName, automaticCategory);
    }

    private IdempotentTransactionResult transferInternal(
            UUID senderId,
            TransferRequest request,
            String idempotencyKey,
            String automaticCategoryName,
            boolean automaticCategory) {
        String key = validateIdempotencyKey(idempotencyKey);
        String recipientEmail = normalizeEmail(request.recipientEmail());
        String description = normalizeDescription(request.description());
        validateAmount(request.amount());

        var existing = transactionRepository.findByInitiatedBy_IdAndIdempotencyKey(senderId, key);
        if (existing.isPresent()) {
            WalletTransaction transaction = existing.get();
            if (transaction.getReceiver().getEmail().equals(recipientEmail)) {
                return replayOrConflict(
                        transaction,
                        TransactionType.TRANSFER,
                        senderId,
                        transaction.getReceiver().getId(),
                        request.categoryId(),
                        request.amount(),
                        description,
                        !automaticCategory);
            }
            throw new IdempotencyConflictException();
        }

        User recipient = userRepository.findByEmailIgnoreCase(recipientEmail)
                .orElseThrow(RecipientNotFoundException::new);
        if (senderId.equals(recipient.getId())) {
            throw new SelfTransferException();
        }
        Category category = resolveTransferCategory(request.categoryId(), automaticCategoryName);

        Map<UUID, Wallet> lockedWallets =
                lockWallets(List.of(senderId, recipient.getId()));
        Wallet senderWallet = lockedWallets.get(senderId);
        Wallet receiverWallet = lockedWallets.get(recipient.getId());
        if (senderWallet == null || receiverWallet == null) {
            throw new WalletNotFoundException();
        }

        existing = transactionRepository.findByInitiatedBy_IdAndIdempotencyKey(senderId, key);
        if (existing.isPresent()) {
            return replayOrConflict(
                    existing.get(),
                    TransactionType.TRANSFER,
                    senderId,
                    recipient.getId(),
                    request.categoryId(),
                    request.amount(),
                    description,
                    !automaticCategory);
        }

        if (senderWallet.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientFundsException();
        }

        senderWallet.setBalance(senderWallet.getBalance().subtract(request.amount()));
        receiverWallet.setBalance(receiverWallet.getBalance().add(request.amount()));
        walletRepository.saveAllAndFlush(List.of(senderWallet, receiverWallet));

        WalletTransaction transaction = transactionRepository.saveAndFlush(new WalletTransaction(
                senderWallet.getUser(),
                receiverWallet.getUser(),
                request.amount(),
                TransactionType.TRANSFER,
                TransactionStatus.COMPLETED,
                category,
                description,
                senderWallet.getUser(),
                key));
        return new IdempotentTransactionResult(TransactionResponse.from(transaction), false);
    }

    private Map<UUID, Wallet> lockWallets(Collection<UUID> userIds) {
        List<Wallet> wallets = walletRepository.findAllByUserIdsForUpdate(userIds);
        Map<UUID, Wallet> walletsByUserId = new HashMap<>();
        for (Wallet wallet : wallets) {
            walletsByUserId.put(wallet.getUser().getId(), wallet);
        }
        return walletsByUserId;
    }

    private IdempotentTransactionResult replayOrConflict(
            WalletTransaction existing,
            TransactionType expectedType,
            UUID expectedSenderId,
            UUID expectedReceiverId,
            Long expectedCategoryId,
            BigDecimal expectedAmount,
            String expectedDescription) {
        return replayOrConflict(
                existing,
                expectedType,
                expectedSenderId,
                expectedReceiverId,
                expectedCategoryId,
                expectedAmount,
                expectedDescription,
                true);
    }

    private IdempotentTransactionResult replayOrConflict(
            WalletTransaction existing,
            TransactionType expectedType,
            UUID expectedSenderId,
            UUID expectedReceiverId,
            Long expectedCategoryId,
            BigDecimal expectedAmount,
            String expectedDescription,
            boolean compareCategory) {
        UUID actualSenderId = existing.getSender() == null ? null : existing.getSender().getId();
        Long actualCategoryId = existing.getCategory() == null ? null : existing.getCategory().getId();
        boolean matches = existing.getTransactionType() == expectedType
                && Objects.equals(actualSenderId, expectedSenderId)
                && Objects.equals(existing.getReceiver().getId(), expectedReceiverId)
                && (!compareCategory || Objects.equals(actualCategoryId, expectedCategoryId))
                && existing.getAmount().compareTo(expectedAmount) == 0
                && Objects.equals(existing.getDescription(), expectedDescription);
        if (!matches) {
            throw new IdempotencyConflictException();
        }
        return new IdempotentTransactionResult(TransactionResponse.from(existing), true);
    }

    private Category resolveTransferCategory(Long categoryId, String automaticCategoryName) {
        if (categoryId == null && automaticCategoryName == null) {
            return null;
        }
        Category category = categoryId != null
                ? categoryRepository.findById(categoryId).orElseThrow(CategoryNotFoundException::new)
                : categoryRepository.findByNameIgnoreCase(automaticCategoryName)
                        .orElseThrow(CategoryNotFoundException::new);
        if (INCOME_CATEGORY.equals(category.getName())) {
            throw new InvalidRequestException("Transfers must use an expense category");
        }
        return category;
    }

    private String validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.trim().length() > 100) {
            throw new InvalidRequestException("Idempotency-Key header is required and must be at most 100 characters");
        }
        return idempotencyKey.trim();
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2 || amount.precision() > 19) {
            throw new InvalidRequestException("Amount must be positive and have no more than two decimal places");
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeDescription(String description) {
        if (description == null) {
            return null;
        }
        String normalized = description.trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
