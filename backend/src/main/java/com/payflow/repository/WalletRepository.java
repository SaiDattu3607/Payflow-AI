package com.payflow.repository;

import java.util.Optional;
import java.util.UUID;

import com.payflow.entity.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WalletRepository extends JpaRepository<Wallet, UUID> {

    Optional<Wallet> findByUser_Id(UUID userId);
}
