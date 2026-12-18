package com.payflow.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import com.payflow.dto.TransactionHistoryResponse;
import com.payflow.dto.TransactionPageResponse;
import com.payflow.exception.InvalidRequestException;
import com.payflow.exception.TransactionNotFoundException;
import com.payflow.repository.TransactionSpecifications;
import com.payflow.repository.WalletTransactionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionQueryService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int EXPORT_PAGE_SIZE = 500;

    private final WalletTransactionRepository transactionRepository;

    public TransactionQueryService(WalletTransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public TransactionPageResponse search(UUID userId, TransactionFilter filter, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("Page must be non-negative and size must be between 1 and 100");
        }
        return query(userId, filter, page, size);
    }

    @Transactional(readOnly = true)
    public TransactionPageResponse exportPage(UUID userId, TransactionFilter filter, int page) {
        if (page < 0) {
            throw new InvalidRequestException("Page must be non-negative");
        }
        return query(userId, filter, page, EXPORT_PAGE_SIZE);
    }

    public TransactionFilter validateFilter(TransactionFilter filter) {
        return normalizeFilter(filter);
    }

    @Transactional(readOnly = true)
    public TransactionHistoryResponse getTransaction(UUID userId, UUID transactionId) {
        return transactionRepository.findVisibleToUser(transactionId, userId)
                .map(transaction -> TransactionHistoryResponse.from(transaction, userId))
                .orElseThrow(TransactionNotFoundException::new);
    }

    private TransactionPageResponse query(UUID userId, TransactionFilter filter, int page, int size) {
        TransactionFilter validated = normalizeFilter(filter);
        Instant fromInclusive = validated.from() == null
                ? null
                : validated.from().atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant toExclusive = validated.to() == null
                ? null
                : validated.to().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        Page<TransactionHistoryResponse> results = transactionRepository.findAll(
                        TransactionSpecifications.forUser(
                                userId,
                                validated.search(),
                                fromInclusive,
                                toExclusive,
                                validated.type(),
                                validated.status(),
                                validated.categoryId()),
                        PageRequest.of(
                                page,
                                size,
                                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))))
                .map(transaction -> TransactionHistoryResponse.from(transaction, userId));
        return TransactionPageResponse.from(results);
    }

    private TransactionFilter normalizeFilter(TransactionFilter filter) {
        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new InvalidRequestException("'from' date must be on or before 'to' date");
        }
        if (filter.categoryId() != null && filter.categoryId() < 1) {
            throw new InvalidRequestException("Category ID must be positive");
        }
        String search = filter.search() == null ? null : filter.search().trim();
        if (search != null && search.length() > 100) {
            throw new InvalidRequestException("Search must not exceed 100 characters");
        }
        return new TransactionFilter(
                search == null || search.isEmpty() ? null : search,
                filter.from(),
                filter.to(),
                filter.type(),
                filter.status(),
                filter.categoryId());
    }
}
