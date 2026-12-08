package com.fintrust.controller;

import com.fintrust.dto.AccountResponse;
import com.fintrust.dto.CreateAccountRequest;
import com.fintrust.security.UserPrincipal;
import com.fintrust.service.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "Bank Accounts", description = "Create and inspect Savings/Current bank accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    @Operation(summary = "Open a new Savings or Current account")
    public ResponseEntity<AccountResponse> createAccount(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(accountService.createAccount(principal.getId(), request));
    }

    @GetMapping
    @Operation(summary = "List accounts owned by current customer")
    public ResponseEntity<List<AccountResponse>> getMyAccounts(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(accountService.getMyAccounts(principal.getId()));
    }

    @GetMapping("/{accountNumber}")
    @Operation(summary = "Get account details by account number")
    public ResponseEntity<AccountResponse> getAccountDetails(
            @PathVariable String accountNumber,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(accountService.getAccountDetails(accountNumber, principal));
    }

    @GetMapping("/{accountNumber}/balance")
    @Operation(summary = "Get current account balance (cached in Redis)")
    public ResponseEntity<Map<String, Object>> getBalance(
            @PathVariable String accountNumber,
            @AuthenticationPrincipal UserPrincipal principal) {
        BigDecimal balance = accountService.getBalance(accountNumber, principal);
        return ResponseEntity.ok(Map.of("accountNumber", accountNumber, "balance", balance, "currency", "USD"));
    }
}
