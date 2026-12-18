package com.payflow.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.payflow.entity.Wallet;

public record WalletResponse(
        UUID walletId,
        BigDecimal balance,
        String currency,
        Instant createdAt,
        Instant updatedAt) {

    public static WalletResponse from(Wallet wallet) {
        return new WalletResponse(
                wallet.getId(),
                wallet.getBalance(),
                "INR",
                wallet.getCreatedAt(),
                wallet.getUpdatedAt());
    }
}
