package com.fintrust.dto;

import java.time.Instant;

public record AuditLogResponse(
    Long id,
    String actorUsername,
    String action,
    String entityType,
    String entityId,
    String details,
    String ipAddress,
    Instant createdAt
) {}
