package com.fintrust.service;

import com.fintrust.dto.TransferRequestDto;
import com.fintrust.dto.TransferResponse;
import com.fintrust.entity.*;
import com.fintrust.exception.AccountInactiveException;
import com.fintrust.exception.DuplicateRequestException;
import com.fintrust.exception.InsufficientBalanceException;
import com.fintrust.repository.AccountRepository;
import com.fintrust.repository.TransactionRepository;
import com.fintrust.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock private AccountRepository accountRepository;
    @Mock private TransactionRepository transactionRepository;
    @Mock private TransferLifecycleService lifecycleService;
    @Mock private AccountService accountService;
    @Mock private AuditService auditService;
    @Mock private NotificationService notificationService;

    private TransferService transferService;

    private UserPrincipal alicePrincipal;
    private Account sender;
    private Account receiver;

    @BeforeEach
    void setUp() {
        TransferExecutionService executionService = new TransferExecutionService(
                accountRepository, transactionRepository, accountService, auditService, notificationService);
        transferService = new TransferService(
                accountRepository, lifecycleService, executionService, auditService);

        User aliceUser = new User();
        aliceUser.setId(1L);
        aliceUser.setUsername("alice");
        aliceUser.setEmail("alice@example.com");
        aliceUser.setPasswordHash("hashed");
        aliceUser.setRoles(Set.of(new Role(RoleName.ROLE_CUSTOMER)));
        alicePrincipal = new UserPrincipal(aliceUser);

        Customer aliceCustomer = new Customer();
        aliceCustomer.setId(10L);
        aliceCustomer.setUser(aliceUser);

        User bobUser = new User();
        bobUser.setId(2L);
        bobUser.setUsername("bob");
        bobUser.setEmail("bob@example.com");
        bobUser.setPasswordHash("hashed");
        bobUser.setRoles(Set.of(new Role(RoleName.ROLE_CUSTOMER)));

        Customer bobCustomer = new Customer();
        bobCustomer.setId(20L);
        bobCustomer.setUser(bobUser);

        sender = new Account();
        sender.setId(100L);
        sender.setAccountNumber("FT1000000001");
        sender.setCustomer(aliceCustomer);
        sender.setAccountType(AccountType.SAVINGS);
        sender.setBalance(new BigDecimal("1000.00"));
        sender.setStatus(AccountStatus.ACTIVE);

        receiver = new Account();
        receiver.setId(200L);
        receiver.setAccountNumber("FT2000000001");
        receiver.setCustomer(bobCustomer);
        receiver.setAccountType(AccountType.SAVINGS);
        receiver.setBalance(new BigDecimal("500.00"));
        receiver.setStatus(AccountStatus.ACTIVE);
    }

    @Test
    void initiateTransfer_Success() {
        TransferRequestDto dto = new TransferRequestDto("FT1000000001", "FT2000000001", new BigDecimal("250.00"), "Rent");
        TransferRequest processing = new TransferRequest();
        processing.setId(1L);

        when(lifecycleService.findExisting("key-1")).thenReturn(Optional.empty());
        when(lifecycleService.createProcessingRecord("key-1", dto, 1L)).thenReturn(processing);
        when(accountRepository.findIdByAccountNumber("FT1000000001")).thenReturn(Optional.of(100L));
        when(accountRepository.findIdByAccountNumber("FT2000000001")).thenReturn(Optional.of(200L));
        when(accountRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(sender));
        when(accountRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(receiver));

        TransferResponse response = transferService.initiateTransfer(dto, "key-1", alicePrincipal);

        assertEquals(TransferStatus.COMPLETED, response.status());
        assertFalse(response.idempotentReplay());
        assertEquals(new BigDecimal("750.00"), sender.getBalance());
        assertEquals(new BigDecimal("750.00"), receiver.getBalance());
        verify(transactionRepository, times(2)).save(any(Transaction.class));
        verify(lifecycleService).markCompleted(eq(1L), anyString());
    }

    @Test
    void initiateTransfer_InsufficientBalance_MarksFailedAndDoesNotDebit() {
        TransferRequestDto dto = new TransferRequestDto("FT1000000001", "FT2000000001", new BigDecimal("5000.00"), "Too much");
        TransferRequest processing = new TransferRequest();
        processing.setId(2L);

        when(lifecycleService.findExisting("key-2")).thenReturn(Optional.empty());
        when(lifecycleService.createProcessingRecord("key-2", dto, 1L)).thenReturn(processing);
        when(accountRepository.findIdByAccountNumber("FT1000000001")).thenReturn(Optional.of(100L));
        when(accountRepository.findIdByAccountNumber("FT2000000001")).thenReturn(Optional.of(200L));
        when(accountRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(sender));
        when(accountRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(receiver));

        assertThrows(InsufficientBalanceException.class,
                () -> transferService.initiateTransfer(dto, "key-2", alicePrincipal));

        assertEquals(new BigDecimal("1000.00"), sender.getBalance());
        assertEquals(new BigDecimal("500.00"), receiver.getBalance());
        verify(transactionRepository, never()).save(any());
        verify(lifecycleService).markFailed(eq(2L), contains("Insufficient balance"));
    }

    @Test
    void initiateTransfer_FrozenReceiver_ThrowsAccountInactive() {
        receiver.setStatus(AccountStatus.FROZEN);
        TransferRequestDto dto = new TransferRequestDto("FT1000000001", "FT2000000001", new BigDecimal("100.00"), "Test");
        TransferRequest processing = new TransferRequest();
        processing.setId(3L);

        when(lifecycleService.findExisting("key-3")).thenReturn(Optional.empty());
        when(lifecycleService.createProcessingRecord("key-3", dto, 1L)).thenReturn(processing);
        when(accountRepository.findIdByAccountNumber("FT1000000001")).thenReturn(Optional.of(100L));
        when(accountRepository.findIdByAccountNumber("FT2000000001")).thenReturn(Optional.of(200L));
        when(accountRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(sender));
        when(accountRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(receiver));

        assertThrows(AccountInactiveException.class,
                () -> transferService.initiateTransfer(dto, "key-3", alicePrincipal));

        verify(lifecycleService).markFailed(eq(3L), contains("Receiver account is not active"));
    }

    @Test
    void initiateTransfer_DuplicateCompletedIdempotencyKey_ReturnsReplayWithoutDebitingAgain() {
        TransferRequest completed = new TransferRequest();
        completed.setIdempotencyKey("key-dup");
        completed.setSenderAccountNumber("FT1000000001");
        completed.setReceiverAccountNumber("FT2000000001");
        completed.setAmount(new BigDecimal("200.00"));
        completed.setStatus(TransferStatus.COMPLETED);
        completed.setReferenceNumber("FTX-ORIG123");

        when(lifecycleService.findExisting("key-dup")).thenReturn(Optional.of(completed));
        when(accountRepository.findByAccountNumber("FT1000000001")).thenReturn(Optional.of(sender));

        TransferRequestDto dto = new TransferRequestDto("FT1000000001", "FT2000000001", new BigDecimal("200.00"), "Retry");
        TransferResponse response = transferService.initiateTransfer(dto, "key-dup", alicePrincipal);

        assertTrue(response.idempotentReplay());
        assertEquals("FTX-ORIG123", response.referenceNumber());
        verify(accountRepository, never()).findByIdForUpdate(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void initiateTransfer_ProcessingIdempotencyKey_ThrowsDuplicateRequest() {
        TransferRequest inFlight = new TransferRequest();
        inFlight.setStatus(TransferStatus.PROCESSING);
        when(lifecycleService.findExisting("key-inflight")).thenReturn(Optional.of(inFlight));

        TransferRequestDto dto = new TransferRequestDto("FT1000000001", "FT2000000001", new BigDecimal("50.00"), "Retry");
        assertThrows(DuplicateRequestException.class,
                () -> transferService.initiateTransfer(dto, "key-inflight", alicePrincipal));
    }
}
