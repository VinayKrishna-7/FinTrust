package com.fintrust.dto;

import com.fintrust.entity.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateAccountStatusRequest(
    @NotNull AccountStatus status,
    String reason
) {}
