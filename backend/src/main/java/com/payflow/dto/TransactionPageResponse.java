package com.payflow.dto;

import java.util.List;

import org.springframework.data.domain.Page;

public record TransactionPageResponse(
        List<TransactionHistoryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean last) {

    public static TransactionPageResponse from(Page<TransactionHistoryResponse> page) {
        return new TransactionPageResponse(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast());
    }
}
