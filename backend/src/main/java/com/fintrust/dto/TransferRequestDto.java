package com.fintrust.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record TransferRequestDto(
    @NotBlank String senderAccountNumber,
    @NotBlank String receiverAccountNumber,
    @NotNull @DecimalMin(value = "0.01", message = "Transfer amount must be greater than zero") BigDecimal amount,
    @Size(max = 255) String description
) {}
