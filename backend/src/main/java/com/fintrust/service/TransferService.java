package com.fintrust.service;

import com.fintrust.dto.TransferRequestDto;
import com.fintrust.dto.TransferResponse;
import com.fintrust.entity.Account;
import com.fintrust.entity.TransferRequest;
import com.fintrust.entity.TransferStatus;
import com.fintrust.exception.DuplicateRequestException;
import com.fintrust.exception.InvalidOperationException;
import com.fintrust.repository.AccountRepository;
import com.fintrust.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Orchestrates idempotent money transfers and delegates atomic execution to TransferExecutionService.
 */
@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final TransferLifecycleService lifecycleService;
    private final TransferExecutionService executionService;
    private final AuditService auditService;

    public TransferService(
            AccountRepository accountRepository,
            TransferLifecycleService lifecycleService,
            TransferExecutionService executionService,
            AuditService auditService) {
        this.accountRepository = accountRepository;
        this.lifecycleService = lifecycleService;
        this.executionService = executionService;
        this.auditService = auditService;
    }

    public TransferResponse initiateTransfer(
            TransferRequestDto dto, String idempotencyKey, UserPrincipal principal) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new InvalidOperationException("Idempotency-Key header is required for transfers");
        }
        if (dto.senderAccountNumber().equals(dto.receiverAccountNumber())) {
            throw new InvalidOperationException("Sender and receiver accounts must be different");
        }

        Optional<TransferRequest> existingOpt = lifecycleService.findExisting(idempotencyKey);
        if (existingOpt.isPresent()) {
            TransferRequest existing = existingOpt.get();
            if (existing.getStatus() == TransferStatus.COMPLETED) {
                Account sender = accountRepository.findByAccountNumber(existing.getSenderAccountNumber()).orElse(null);
                return new TransferResponse(
                        idempotencyKey,
                        existing.getReferenceNumber(),
                        existing.getSenderAccountNumber(),
                        existing.getReceiverAccountNumber(),
                        existing.getAmount(),
                        sender != null ? sender.getBalance() : null,
                        TransferStatus.COMPLETED,
                        true,
                        "Duplicate request ignored via idempotency key. Returning original result.",
                        existing.getUpdatedAt()
                );
            }
            if (existing.getStatus() == TransferStatus.PROCESSING) {
                throw new DuplicateRequestException("Transfer with this idempotency key is currently processing.");
            }
            throw new DuplicateRequestException("Transfer with this idempotency key previously failed: "
                    + existing.getFailureReason());
        }

        TransferRequest transferReq = lifecycleService.createProcessingRecord(idempotencyKey, dto, principal.getId());

        try {
            TransferResponse response = executionService.executeTransferAtomically(dto, idempotencyKey, principal);
            lifecycleService.markCompleted(transferReq.getId(), response.referenceNumber());
            return response;
        } catch (RuntimeException ex) {
            lifecycleService.markFailed(transferReq.getId(), ex.getMessage());
            auditService.logIsolated(principal.getUsername(), "TRANSFER_FAILED", "TRANSFER",
                    idempotencyKey, "Transfer failed and rolled back: " + ex.getMessage());
            throw ex;
        }
    }
}
