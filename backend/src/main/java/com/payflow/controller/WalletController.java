package com.payflow.controller;

import java.util.UUID;

import com.payflow.dto.DepositRequest;
import com.payflow.dto.TransactionResponse;
import com.payflow.dto.WalletResponse;
import com.payflow.security.PayflowUserDetails;
import com.payflow.service.IdempotentTransactionResult;
import com.payflow.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wallet")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping
    public WalletResponse getWallet(@AuthenticationPrincipal PayflowUserDetails user) {
        return walletService.getWallet(user.getUserId());
    }

    @PostMapping("/deposits")
    public ResponseEntity<TransactionResponse> deposit(
            @AuthenticationPrincipal PayflowUserDetails user,
            @Valid @RequestBody DepositRequest request,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) {
        IdempotentTransactionResult result =
                walletService.deposit(user.getUserId(), request, idempotencyKey);
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(result.transaction());
    }
}
