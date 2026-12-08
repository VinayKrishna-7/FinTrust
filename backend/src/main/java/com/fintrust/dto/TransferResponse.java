package com.fintrust.dto;

import com.fintrust.entity.TransferStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record TransferResponse(
    String idempotencyKey,
    String referenceNumber,
    String senderAccountNumber,
    String receiverAccountNumber,
    BigDecimal amount,
    BigDecimal senderBalanceAfter,
    TransferStatus status,
    boolean idempotentReplay,
    String message,
    Instant timestamp
) {}
