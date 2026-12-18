package com.payflow.service;

import java.time.LocalDate;

import com.payflow.entity.TransactionStatus;
import com.payflow.entity.TransactionType;

public record TransactionFilter(
        String search,
        LocalDate from,
        LocalDate to,
        TransactionType type,
        TransactionStatus status,
        Long categoryId) {}
