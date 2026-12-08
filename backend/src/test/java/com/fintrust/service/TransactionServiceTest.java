package com.fintrust.service;

import com.fintrust.dto.DepositWithdrawRequest;
import com.fintrust.dto.TransactionResponse;
import com.fintrust.entity.*;
import com.fintrust.exception.InsufficientBalanceException;
import com.fintrust.repository.AccountRepository;
import com.fintrust.repository.CustomerRepository;
import com.fintrust.repository.TransactionRepository;
import com.fintrust.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock private AccountRepository accountRepository;
    @Mock private TransactionRepository transactionRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private AccountService accountService;
    @Mock private AuditService auditService;
    @Mock private NotificationService notificationService;

    @InjectMocks
    private TransactionService transactionService;

    private UserPrincipal principal;
    private Account account;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        user.setEmail("alice@example.com");
        user.setPasswordHash("hashed");
        user.setRoles(Set.of(new Role(RoleName.ROLE_CUSTOMER)));
        principal = new UserPrincipal(user);

        Customer customer = new Customer();
        customer.setId(10L);
        customer.setUser(user);

        account = new Account();
        account.setId(100L);
        account.setAccountNumber("FT1000000001");
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("1000.00"));
        account.setStatus(AccountStatus.ACTIVE);
    }

    @Test
    void deposit_IncreasesBalanceAndCreatesTransaction() {
        when(accountRepository.findByAccountNumberForUpdate("FT1000000001")).thenReturn(Optional.of(account));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction tx = inv.getArgument(0);
            tx.setId(1L);
            return tx;
        });

        TransactionResponse res = transactionService.deposit(
                new DepositWithdrawRequest("FT1000000001", new BigDecimal("250.00"), "Payroll"), principal);

        assertEquals(new BigDecimal("1250.00"), account.getBalance());
        assertEquals(TransactionType.DEPOSIT, res.transactionType());
        assertEquals(new BigDecimal("1250.00"), res.balanceAfter());
        verify(notificationService).publishNotification(any());
    }

    @Test
    void withdraw_InsufficientFunds_ThrowsException() {
        when(accountRepository.findByAccountNumberForUpdate("FT1000000001")).thenReturn(Optional.of(account));

        assertThrows(InsufficientBalanceException.class, () -> transactionService.withdraw(
                new DepositWithdrawRequest("FT1000000001", new BigDecimal("2000.00"), "ATM"), principal));

        assertEquals(new BigDecimal("1000.00"), account.getBalance());
        verify(transactionRepository, never()).save(any());
    }
}
