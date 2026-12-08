package com.fintrust.dto;

import java.time.Instant;
import java.time.LocalDate;

public record CustomerResponse(
    Long id,
    Long userId,
    String username,
    String email,
    String firstName,
    String lastName,
    String phone,
    String address,
    LocalDate dateOfBirth,
    boolean kycVerified,
    Instant createdAt
) {}
