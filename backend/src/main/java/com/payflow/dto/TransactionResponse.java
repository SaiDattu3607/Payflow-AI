package com.payflow.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.payflow.entity.TransactionStatus;
import com.payflow.entity.TransactionType;
import com.payflow.entity.WalletTransaction;

public record TransactionResponse(
        UUID transactionId,
        TransactionType type,
        String sender,
        String receiver,
        BigDecimal amount,
        TransactionStatus status,
        String description,
        Instant createdAt) {

    public static TransactionResponse from(WalletTransaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getTransactionType(),
                transaction.getSender() == null ? null : transaction.getSender().getEmail(),
                transaction.getReceiver().getEmail(),
                transaction.getAmount(),
                transaction.getStatus(),
                transaction.getDescription(),
                transaction.getCreatedAt());
    }
}
