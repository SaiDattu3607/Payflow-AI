package com.payflow.repository;

import java.util.Optional;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.payflow.entity.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface WalletRepository extends JpaRepository<Wallet, UUID> {

    Optional<Wallet> findByUser_Id(UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Wallet w where w.user.id in :userIds order by w.user.id")
    List<Wallet> findAllByUserIdsForUpdate(@Param("userIds") Collection<UUID> userIds);

}
