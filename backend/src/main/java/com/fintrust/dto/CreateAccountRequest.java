package com.fintrust.dto;

import com.fintrust.entity.AccountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CreateAccountRequest(
    @NotNull AccountType accountType,
    @DecimalMin(value = "0.00", message = "Initial deposit cannot be negative") BigDecimal initialDeposit
) {}
