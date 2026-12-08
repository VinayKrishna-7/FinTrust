package com.fintrust.dto;

import com.fintrust.entity.AccountStatus;
import com.fintrust.entity.AccountType;
import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(
    Long id,
    String accountNumber,
    Long customerId,
    String ownerName,
    AccountType accountType,
    BigDecimal balance,
    String currency,
    AccountStatus status,
    Long version,
    Instant createdAt
) {}
