package com.fintrust.controller;

import com.fintrust.dto.*;
import com.fintrust.security.UserPrincipal;
import com.fintrust.service.AccountService;
import com.fintrust.service.AuditService;
import com.fintrust.service.CustomerService;
import com.fintrust.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAnyRole('ADMIN', 'BANK_EMPLOYEE')")
@Tag(name = "Admin & Employee Operations", description = "Manage customers, accounts, transaction monitoring, and audit logs")
public class AdminController {

    private final CustomerService customerService;
    private final AccountService accountService;
    private final TransactionService transactionService;
    private final AuditService auditService;

    public AdminController(
            CustomerService customerService,
            AccountService accountService,
            TransactionService transactionService,
            AuditService auditService) {
        this.customerService = customerService;
        this.accountService = accountService;
        this.transactionService = transactionService;
        this.auditService = auditService;
    }

    @GetMapping("/customers")
    @Operation(summary = "View all registered customers")
    public ResponseEntity<Page<CustomerResponse>> getCustomers(@PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(customerService.getAllCustomers(pageable));
    }

    @GetMapping("/accounts")
    @Operation(summary = "View all bank accounts")
    public ResponseEntity<Page<AccountResponse>> getAccounts(@PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(accountService.getAllAccounts(pageable));
    }

    @PatchMapping("/accounts/{accountNumber}/status")
    @Operation(summary = "Activate, freeze, or close an account")
    public ResponseEntity<AccountResponse> updateAccountStatus(
            @PathVariable String accountNumber,
            @Valid @RequestBody UpdateAccountStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(accountService.updateAccountStatus(accountNumber, request, principal.getUsername()));
    }

    @GetMapping("/transactions")
    @Operation(summary = "Monitor all platform transactions")
    public ResponseEntity<Page<TransactionResponse>> getAllTransactions(@PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(transactionService.getAllTransactions(pageable));
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "View security and financial audit logs (Admin only)")
    public ResponseEntity<Page<AuditLogResponse>> getAuditLogs(@PageableDefault(size = 30) Pageable pageable) {
        return ResponseEntity.ok(auditService.getAuditLogs(pageable));
    }
}
