package com.payflow.controller;

import com.payflow.dto.TransactionResponse;
import com.payflow.dto.TransferRequest;
import com.payflow.security.PayflowUserDetails;
import com.payflow.service.IdempotentTransactionResult;
import com.payflow.service.TransactionCategorizationService;
import com.payflow.service.TransferCategorization;
import com.payflow.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final WalletService walletService;
    private final TransactionCategorizationService categorizationService;

    public TransferController(
            WalletService walletService, TransactionCategorizationService categorizationService) {
        this.walletService = walletService;
        this.categorizationService = categorizationService;
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> transfer(
            @AuthenticationPrincipal PayflowUserDetails user,
            @Valid @RequestBody TransferRequest request,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) {
        TransferCategorization categorization = categorizationService.categorize(request);
        IdempotentTransactionResult result = walletService.transfer(
                user.getUserId(),
                request,
                idempotencyKey,
                categorization.categoryName(),
                categorization.automatic());
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(result.transaction());
    }
}
