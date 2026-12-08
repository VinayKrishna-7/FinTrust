package com.fintrust.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record StatementResponse(
    String accountNumber,
    String accountHolderName,
    String accountType,
    BigDecimal currentBalance,
    LocalDate startDate,
    LocalDate endDate,
    List<TransactionResponse> transactions
) {}
