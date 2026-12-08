package com.fintrust.service;

import com.fintrust.dto.DepositWithdrawRequest;
import com.fintrust.dto.NotificationEvent;
import com.fintrust.dto.TransactionResponse;
import com.fintrust.entity.*;
import com.fintrust.exception.AccountInactiveException;
import com.fintrust.exception.InsufficientBalanceException;
import com.fintrust.exception.ResourceNotFoundException;
import com.fintrust.repository.AccountRepository;
import com.fintrust.repository.CustomerRepository;
import com.fintrust.repository.TransactionRepository;
import com.fintrust.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class TransactionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final CustomerRepository customerRepository;
    private final AccountService accountService;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public TransactionService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            CustomerRepository customerRepository,
            AccountService accountService,
            AuditService auditService,
            NotificationService notificationService) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.customerRepository = customerRepository;
        this.accountService = accountService;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @Transactional(rollbackFor = Exception.class)
    public TransactionResponse deposit(DepositWithdrawRequest request, UserPrincipal principal) {
        Account account = accountRepository.findByAccountNumberForUpdate(request.accountNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + request.accountNumber()));

        accountService.verifyOwnershipOrStaff(account, principal);
        validateActiveAccount(account);

        BigDecimal newBalance = account.getBalance().add(request.amount());
        account.setBalance(newBalance);
        accountRepository.save(account);
        accountService.evictBalanceCache(account.getAccountNumber());

        Transaction tx = new Transaction();
        tx.setReferenceNumber(generateReference());
        tx.setAccount(account);
        tx.setTransactionType(TransactionType.DEPOSIT);
        tx.setAmount(request.amount());
        tx.setBalanceAfter(newBalance);
        tx.setStatus(TransactionStatus.COMPLETED);
        tx.setDescription(request.description() != null && !request.description().isBlank()
                ? request.description() : "Cash/Simulated Deposit");
        Transaction saved = transactionRepository.save(tx);

        auditService.log(principal.getUsername(), "DEPOSIT", "ACCOUNT", account.getAccountNumber(),
                "Deposited " + request.amount() + " | Ref: " + saved.getReferenceNumber());

        notificationService.publishNotification(new NotificationEvent(
                account.getCustomer().getUser().getId(),
                "Deposit Confirmed",
                "$" + request.amount().stripTrailingZeros().toPlainString()
                        + " deposited to account " + account.getAccountNumber()
                        + ". Ref: " + saved.getReferenceNumber(),
                NotificationType.DEPOSIT
        ));

        return toResponse(saved);
    }

    @Transactional(rollbackFor = Exception.class)
    public TransactionResponse withdraw(DepositWithdrawRequest request, UserPrincipal principal) {
        Account account = accountRepository.findByAccountNumberForUpdate(request.accountNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + request.accountNumber()));

        accountService.verifyOwnershipOrStaff(account, principal);
        validateActiveAccount(account);

        if (account.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientBalanceException("Insufficient balance in account " + account.getAccountNumber());
        }

        BigDecimal newBalance = account.getBalance().subtract(request.amount());
        account.setBalance(newBalance);
        accountRepository.save(account);
        accountService.evictBalanceCache(account.getAccountNumber());

        Transaction tx = new Transaction();
        tx.setReferenceNumber(generateReference());
        tx.setAccount(account);
        tx.setTransactionType(TransactionType.WITHDRAWAL);
        tx.setAmount(request.amount());
        tx.setBalanceAfter(newBalance);
        tx.setStatus(TransactionStatus.COMPLETED);
        tx.setDescription(request.description() != null && !request.description().isBlank()
                ? request.description() : "Cash/Simulated Withdrawal");
        Transaction saved = transactionRepository.save(tx);

        auditService.log(principal.getUsername(), "WITHDRAWAL", "ACCOUNT", account.getAccountNumber(),
                "Withdrew " + request.amount() + " | Ref: " + saved.getReferenceNumber());

        notificationService.publishNotification(new NotificationEvent(
                account.getCustomer().getUser().getId(),
                "Withdrawal Confirmed",
                "$" + request.amount().stripTrailingZeros().toPlainString()
                        + " withdrawn from account " + account.getAccountNumber()
                        + ". Ref: " + saved.getReferenceNumber(),
                NotificationType.WITHDRAWAL
        ));

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> getMyTransactions(Long userId, Pageable pageable) {
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
        return transactionRepository.findByCustomerIdOrderByCreatedAtDesc(customer.getId(), pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> getAccountTransactions(
            String accountNumber, UserPrincipal principal, Pageable pageable) {
        Account account = accountRepository.findByAccountNumberWithOwner(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));
        accountService.verifyOwnershipOrStaff(account, principal);
        return transactionRepository.findByAccountIdOrderByCreatedAtDesc(account.getId(), pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> getAllTransactions(Pageable pageable) {
        return transactionRepository.findAllByOrderByCreatedAtDesc(pageable).map(this::toResponse);
    }

    public TransactionResponse toResponse(Transaction t) {
        return new TransactionResponse(
                t.getId(),
                t.getReferenceNumber(),
                t.getAccount().getAccountNumber(),
                t.getCounterpartyAccountNumber(),
                t.getTransactionType(),
                t.getAmount(),
                t.getBalanceAfter(),
                t.getStatus(),
                t.getDescription(),
                t.getCreatedAt()
        );
    }

    private void validateActiveAccount(Account account) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountInactiveException("Account " + account.getAccountNumber()
                    + " is not active (status: " + account.getStatus() + ")");
        }
    }

    public static String generateReference() {
        return "FTX-" + UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase();
    }
}
