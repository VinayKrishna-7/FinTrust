package com.fintrust.service;

import com.fintrust.dto.NotificationEvent;
import com.fintrust.dto.TransferRequestDto;
import com.fintrust.dto.TransferResponse;
import com.fintrust.entity.*;
import com.fintrust.exception.AccountInactiveException;
import com.fintrust.exception.InsufficientBalanceException;
import com.fintrust.exception.ResourceNotFoundException;
import com.fintrust.repository.AccountRepository;
import com.fintrust.repository.TransactionRepository;
import com.fintrust.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Separate Spring bean so Spring AOP @Transactional proxy always wraps
 * executeTransferAtomically in a real database transaction (never self-invoked).
 */
@Service
public class TransferExecutionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final AccountService accountService;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public TransferExecutionService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            AccountService accountService,
            AuditService auditService,
            NotificationService notificationService) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.accountService = accountService;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @Transactional(rollbackFor = Exception.class)
    public TransferResponse executeTransferAtomically(
            TransferRequestDto dto, String idempotencyKey, UserPrincipal principal) {

        // Fetch only IDs first so entities are not cached in Hibernate L1 cache before locking
        Long senderId = accountRepository.findIdByAccountNumber(dto.senderAccountNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Sender account not found: " + dto.senderAccountNumber()));
        Long receiverId = accountRepository.findIdByAccountNumber(dto.receiverAccountNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Receiver account not found: " + dto.receiverAccountNumber()));

        // Deterministic ascending ID lock order prevents deadlocks on opposing concurrent transfers
        Long firstId = Math.min(senderId, receiverId);
        Long secondId = Math.max(senderId, receiverId);

        Account firstLocked = accountRepository.findByIdForUpdate(firstId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + firstId));
        Account secondLocked = accountRepository.findByIdForUpdate(secondId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + secondId));

        Account sender = firstLocked.getId().equals(senderId) ? firstLocked : secondLocked;
        Account receiver = firstLocked.getId().equals(receiverId) ? firstLocked : secondLocked;

        // 1. Validate sender account & ownership
        accountService.verifyOwnershipOrStaff(sender, principal);
        if (sender.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountInactiveException("Sender account is not active: " + sender.getStatus());
        }

        // 2. Validate receiver account
        if (receiver.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountInactiveException("Receiver account is not active: " + receiver.getStatus());
        }

        // 3. Check available balance
        if (sender.getBalance().compareTo(dto.amount()) < 0) {
            throw new InsufficientBalanceException("Insufficient balance in sender account " + sender.getAccountNumber());
        }

        // 4. Debit sender
        BigDecimal senderNewBalance = sender.getBalance().subtract(dto.amount());
        sender.setBalance(senderNewBalance);
        accountRepository.save(sender);

        // 5. Credit receiver
        BigDecimal receiverNewBalance = receiver.getBalance().add(dto.amount());
        receiver.setBalance(receiverNewBalance);
        accountRepository.save(receiver);

        // 6. Save dual ledger transaction records
        String baseRef = TransactionService.generateReference();
        String note = dto.description() != null && !dto.description().isBlank()
                ? dto.description() : "Fund transfer";

        Transaction debitTx = new Transaction();
        debitTx.setReferenceNumber(baseRef + "-DR");
        debitTx.setAccount(sender);
        debitTx.setCounterpartyAccountNumber(receiver.getAccountNumber());
        debitTx.setTransactionType(TransactionType.TRANSFER_OUT);
        debitTx.setAmount(dto.amount());
        debitTx.setBalanceAfter(senderNewBalance);
        debitTx.setStatus(TransactionStatus.COMPLETED);
        debitTx.setDescription(note + " -> " + receiver.getAccountNumber());
        transactionRepository.save(debitTx);

        Transaction creditTx = new Transaction();
        creditTx.setReferenceNumber(baseRef + "-CR");
        creditTx.setAccount(receiver);
        creditTx.setCounterpartyAccountNumber(sender.getAccountNumber());
        creditTx.setTransactionType(TransactionType.TRANSFER_IN);
        creditTx.setAmount(dto.amount());
        creditTx.setBalanceAfter(receiverNewBalance);
        creditTx.setStatus(TransactionStatus.COMPLETED);
        creditTx.setDescription(note + " <- " + sender.getAccountNumber());
        transactionRepository.save(creditTx);

        accountService.evictBalanceCache(sender.getAccountNumber());
        accountService.evictBalanceCache(receiver.getAccountNumber());

        auditService.log(principal.getUsername(), "TRANSFER_COMPLETED", "TRANSFER", baseRef,
                "Transferred " + dto.amount() + " from " + sender.getAccountNumber()
                        + " to " + receiver.getAccountNumber());

        String formattedAmount = "$" + dto.amount().stripTrailingZeros().toPlainString();
        notificationService.publishNotification(new NotificationEvent(
                sender.getCustomer().getUser().getId(),
                "Transfer Sent",
                formattedAmount + " transferred from " + sender.getAccountNumber()
                        + " to " + receiver.getAccountNumber() + ". Ref: " + baseRef,
                NotificationType.TRANSFER
        ));
        notificationService.publishNotification(new NotificationEvent(
                receiver.getCustomer().getUser().getId(),
                "Transfer Received",
                formattedAmount + " received in account " + receiver.getAccountNumber()
                        + " from " + sender.getAccountNumber() + ". Ref: " + baseRef,
                NotificationType.TRANSFER
        ));

        return new TransferResponse(
                idempotencyKey,
                baseRef,
                sender.getAccountNumber(),
                receiver.getAccountNumber(),
                dto.amount(),
                senderNewBalance,
                TransferStatus.COMPLETED,
                false,
                "Transfer completed successfully",
                Instant.now()
        );
    }
}
