package com.payflow.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.payflow.entity.TransactionDirection;
import com.payflow.entity.TransactionStatus;
import com.payflow.entity.TransactionType;
import com.payflow.entity.User;
import com.payflow.entity.WalletTransaction;

public record TransactionHistoryResponse(
        UUID transactionId,
        BigDecimal amount,
        TransactionPartyResponse sender,
        TransactionPartyResponse receiver,
        TransactionDirection direction,
        TransactionType type,
        String category,
        String description,
        TransactionStatus status,
        Instant timestamp) {

    public static TransactionHistoryResponse from(WalletTransaction transaction, UUID currentUserId) {
        User sender = transaction.getSender();
        User receiver = transaction.getReceiver();
        TransactionDirection direction = sender != null && sender.getId().equals(currentUserId)
                ? TransactionDirection.OUTGOING
                : TransactionDirection.INCOMING;

        return new TransactionHistoryResponse(
                transaction.getId(),
                transaction.getAmount(),
                party(sender),
                party(receiver),
                direction,
                transaction.getTransactionType(),
                transaction.getCategory() == null ? "Other" : transaction.getCategory().getName(),
                transaction.getDescription(),
                transaction.getStatus(),
                transaction.getCreatedAt());
    }

    private static TransactionPartyResponse party(User user) {
        return user == null ? null : new TransactionPartyResponse(user.getName(), user.getEmail());
    }
}
