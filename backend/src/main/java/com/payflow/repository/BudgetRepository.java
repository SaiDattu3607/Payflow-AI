package com.payflow.repository;

import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;

import com.payflow.entity.Budget;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BudgetRepository extends JpaRepository<Budget, UUID> {

    Optional<Budget> findByUser_IdAndCategory_IdAndMonth(
            UUID userId, Long categoryId, YearMonth month);
}
