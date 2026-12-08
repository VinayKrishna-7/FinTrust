package com.fintrust.controller;

import com.fintrust.dto.DepositWithdrawRequest;
import com.fintrust.dto.TransactionResponse;
import com.fintrust.dto.TransferRequestDto;
import com.fintrust.dto.TransferResponse;
import com.fintrust.security.UserPrincipal;
import com.fintrust.service.TransactionService;
import com.fintrust.service.TransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/transactions")
@Tag(name = "Transactions & Transfers", description = "Deposits, withdrawals, idempotent transfers, and history")
public class TransactionController {

    private final TransactionService transactionService;
    private final TransferService transferService;

    public TransactionController(TransactionService transactionService, TransferService transferService) {
        this.transactionService = transactionService;
        this.transferService = transferService;
    }

    @PostMapping("/deposit")
    @Operation(summary = "Deposit funds into an active account")
    public ResponseEntity<TransactionResponse> deposit(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody DepositWithdrawRequest request) {
        return ResponseEntity.ok(transactionService.deposit(request, principal));
    }

    @PostMapping("/withdraw")
    @Operation(summary = "Withdraw funds from an active account")
    public ResponseEntity<TransactionResponse> withdraw(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody DepositWithdrawRequest request) {
        return ResponseEntity.ok(transactionService.withdraw(request, principal));
    }

    @PostMapping("/transfer")
    @Operation(summary = "Transfer money atomically between accounts with Idempotency-Key")
    public ResponseEntity<TransferResponse> transfer(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody TransferRequestDto request) {
        return ResponseEntity.ok(transferService.initiateTransfer(request, idempotencyKey, principal));
    }

    @GetMapping("/my")
    @Operation(summary = "Get paginated transaction history for logged-in customer")
    public ResponseEntity<Page<TransactionResponse>> getMyTransactions(
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(transactionService.getMyTransactions(principal.getId(), pageable));
    }

    @GetMapping("/account/{accountNumber}")
    @Operation(summary = "Get paginated transaction history for a specific account")
    public ResponseEntity<Page<TransactionResponse>> getAccountTransactions(
            @PathVariable String accountNumber,
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(transactionService.getAccountTransactions(accountNumber, principal, pageable));
    }
}
