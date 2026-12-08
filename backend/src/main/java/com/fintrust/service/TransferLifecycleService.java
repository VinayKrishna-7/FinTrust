package com.fintrust.service;

import com.fintrust.dto.TransferRequestDto;
import com.fintrust.entity.TransferRequest;
import com.fintrust.entity.TransferStatus;
import com.fintrust.exception.DuplicateRequestException;
import com.fintrust.repository.TransferRequestRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Manages TransferRequest lifecycle in isolated REQUIRES_NEW transactions so
 * idempotency records and failure statuses are preserved even when the main transfer rolls back.
 */
@Service
public class TransferLifecycleService {

    private final TransferRequestRepository transferRequestRepository;

    public TransferLifecycleService(TransferRequestRepository transferRequestRepository) {
        this.transferRequestRepository = transferRequestRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<TransferRequest> findExisting(String idempotencyKey) {
        return transferRequestRepository.findByIdempotencyKey(idempotencyKey);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public TransferRequest createProcessingRecord(String idempotencyKey, TransferRequestDto dto, Long userId) {
        TransferRequest req = new TransferRequest();
        req.setIdempotencyKey(idempotencyKey);
        req.setSenderAccountNumber(dto.senderAccountNumber());
        req.setReceiverAccountNumber(dto.receiverAccountNumber());
        req.setAmount(dto.amount());
        req.setStatus(TransferStatus.PROCESSING);
        req.setInitiatedByUserId(userId);
        try {
            return transferRequestRepository.saveAndFlush(req);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateRequestException("Duplicate idempotency key detected: " + idempotencyKey);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markCompleted(Long transferRequestId, String referenceNumber) {
        transferRequestRepository.findById(transferRequestId).ifPresent(req -> {
            req.setStatus(TransferStatus.COMPLETED);
            req.setReferenceNumber(referenceNumber);
            transferRequestRepository.save(req);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(Long transferRequestId, String reason) {
        transferRequestRepository.findById(transferRequestId).ifPresent(req -> {
            req.setStatus(TransferStatus.FAILED);
            req.setFailureReason(reason != null && reason.length() > 255 ? reason.substring(0, 255) : reason);
            transferRequestRepository.save(req);
        });
    }
}
