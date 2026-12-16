package com.payflow.repository;

import java.util.Optional;
import java.util.UUID;

import com.payflow.entity.WalletTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, UUID> {

    Optional<WalletTransaction> findByInitiatedBy_IdAndIdempotencyKey(UUID userId, String idempotencyKey);
}
