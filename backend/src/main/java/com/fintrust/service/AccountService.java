package com.fintrust.service;

import com.fintrust.dto.AccountResponse;
import com.fintrust.dto.CreateAccountRequest;
import com.fintrust.dto.UpdateAccountStatusRequest;
import com.fintrust.entity.*;
import com.fintrust.exception.InvalidOperationException;
import com.fintrust.exception.ResourceNotFoundException;
import com.fintrust.exception.UnauthorizedAccessException;
import com.fintrust.repository.AccountRepository;
import com.fintrust.repository.CustomerRepository;
import com.fintrust.repository.TransactionRepository;
import com.fintrust.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String BALANCE_CACHE_PREFIX = "fintrust:balance:";

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final TransactionRepository transactionRepository;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final StringRedisTemplate redisTemplate;
    private final boolean redisEnabled;

    public AccountService(
            AccountRepository accountRepository,
            CustomerRepository customerRepository,
            TransactionRepository transactionRepository,
            AuditService auditService,
            NotificationService notificationService,
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            @Value("${fintrust.redis.enabled:false}") boolean redisEnabled) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.transactionRepository = transactionRepository;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
        this.redisEnabled = redisEnabled && this.redisTemplate != null;
    }

    @Transactional(rollbackFor = Exception.class)
    public AccountResponse createAccount(Long userId, CreateAccountRequest request) {
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found for user"));

        BigDecimal initialDeposit = request.initialDeposit() != null ? request.initialDeposit() : BigDecimal.ZERO;

        Account account = new Account();
        account.setAccountNumber(generateUniqueAccountNumber());
        account.setCustomer(customer);
        account.setAccountType(request.accountType());
        account.setBalance(initialDeposit);
        account.setCurrency("USD");
        account.setStatus(AccountStatus.ACTIVE);

        Account saved = accountRepository.save(account);

        if (initialDeposit.compareTo(BigDecimal.ZERO) > 0) {
            Transaction tx = new Transaction();
            tx.setReferenceNumber("FTX-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase());
            tx.setAccount(saved);
            tx.setTransactionType(TransactionType.DEPOSIT);
            tx.setAmount(initialDeposit);
            tx.setBalanceAfter(initialDeposit);
            tx.setStatus(TransactionStatus.COMPLETED);
            tx.setDescription("Opening deposit for " + request.accountType() + " account");
            transactionRepository.save(tx);
        }

        cacheBalance(saved.getAccountNumber(), saved.getBalance());
        auditService.log(customer.getUser().getUsername(), "ACCOUNT_CREATED", "ACCOUNT",
                saved.getAccountNumber(), "Created " + saved.getAccountType() + " account");
        notificationService.publishNotification(new com.fintrust.dto.NotificationEvent(
                customer.getUser().getId(),
                "New Bank Account Opened",
                "Your " + saved.getAccountType() + " account " + saved.getAccountNumber() + " is now ACTIVE.",
                NotificationType.ACCOUNT
        ));

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> getMyAccounts(Long userId) {
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
        return accountRepository.findByCustomerIdOrderByCreatedAtDesc(customer.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccountDetails(String accountNumber, UserPrincipal principal) {
        Account account = accountRepository.findByAccountNumberWithOwner(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));
        verifyOwnershipOrStaff(account, principal);
        cacheBalance(account.getAccountNumber(), account.getBalance());
        return toResponse(account);
    }

    @Transactional(readOnly = true)
    public BigDecimal getBalance(String accountNumber, UserPrincipal principal) {
        Account account = accountRepository.findByAccountNumberWithOwner(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));
        verifyOwnershipOrStaff(account, principal);

        if (redisEnabled) {
            try {
                String cached = redisTemplate.opsForValue().get(BALANCE_CACHE_PREFIX + accountNumber);
                if (cached != null) {
                    return new BigDecimal(cached);
                }
            } catch (Exception ex) {
                log.debug("Redis read skipped: {}", ex.getMessage());
            }
        }
        cacheBalance(accountNumber, account.getBalance());
        return account.getBalance();
    }

    @Transactional(readOnly = true)
    public Page<AccountResponse> getAllAccounts(Pageable pageable) {
        return accountRepository.findAll(pageable).map(this::toResponse);
    }

    @Transactional(rollbackFor = Exception.class)
    public AccountResponse updateAccountStatus(
            String accountNumber, UpdateAccountStatusRequest request, String actorUsername) {
        Account account = accountRepository.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));

        if (account.getStatus() == AccountStatus.CLOSED && request.status() != AccountStatus.CLOSED) {
            throw new InvalidOperationException("Closed accounts cannot be reopened");
        }

        account.setStatus(request.status());
        Account saved = accountRepository.save(account);
        evictBalanceCache(accountNumber);

        auditService.log(actorUsername, "ACCOUNT_STATUS_CHANGED", "ACCOUNT", accountNumber,
                "Status updated to " + request.status() + (request.reason() != null ? ": " + request.reason() : ""));
        notificationService.publishNotification(new com.fintrust.dto.NotificationEvent(
                saved.getCustomer().getUser().getId(),
                "Account Status Updated",
                "Account " + accountNumber + " status changed to " + request.status() + ".",
                NotificationType.SECURITY
        ));

        return toResponse(saved);
    }

    public void verifyOwnershipOrStaff(Account account, UserPrincipal principal) {
        if (principal.hasAnyRole("ROLE_ADMIN", "ROLE_BANK_EMPLOYEE")) {
            return;
        }
        if (!account.getCustomer().getUser().getId().equals(principal.getId())) {
            throw new UnauthorizedAccessException("You are not authorized to access account " + account.getAccountNumber());
        }
    }

    public void cacheBalance(String accountNumber, BigDecimal balance) {
        if (!redisEnabled) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(BALANCE_CACHE_PREFIX + accountNumber, balance.toPlainString(), Duration.ofMinutes(5));
        } catch (Exception ex) {
            log.debug("Redis cache write skipped: {}", ex.getMessage());
        }
    }

    public void evictBalanceCache(String accountNumber) {
        if (!redisEnabled) {
            return;
        }
        try {
            redisTemplate.delete(BALANCE_CACHE_PREFIX + accountNumber);
        } catch (Exception ex) {
            log.debug("Redis cache eviction skipped: {}", ex.getMessage());
        }
    }

    public AccountResponse toResponse(Account a) {
        String ownerName = a.getCustomer().getFirstName() + " " + a.getCustomer().getLastName();
        return new AccountResponse(
                a.getId(),
                a.getAccountNumber(),
                a.getCustomer().getId(),
                ownerName,
                a.getAccountType(),
                a.getBalance(),
                a.getCurrency(),
                a.getStatus(),
                a.getVersion(),
                a.getCreatedAt()
        );
    }

    private String generateUniqueAccountNumber() {
        for (int attempt = 0; attempt < 10; attempt++) {
            long num = 1000000000L + Math.abs(RANDOM.nextLong()) % 9000000000L;
            String candidate = "FT" + num;
            if (!accountRepository.existsByAccountNumber(candidate)) {
                return candidate;
            }
        }
        throw new InvalidOperationException("Unable to generate unique account number");
    }
}
