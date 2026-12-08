package com.fintrust.dto;

import com.fintrust.entity.TransactionStatus;
import com.fintrust.entity.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(
    Long id,
    String referenceNumber,
    String accountNumber,
    String counterpartyAccountNumber,
    TransactionType transactionType,
    BigDecimal amount,
    BigDecimal balanceAfter,
    TransactionStatus status,
    String description,
    Instant createdAt
) {}
