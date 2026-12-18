package com.payflow.service;

import com.payflow.dto.TransactionResponse;

public record IdempotentTransactionResult(TransactionResponse transaction, boolean replayed) {}
