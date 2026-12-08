package com.fintrust.dto;

import com.fintrust.entity.NotificationType;
import java.time.Instant;

public record NotificationResponse(
    Long id,
    String title,
    String message,
    NotificationType notificationType,
    boolean read,
    Instant createdAt
) {}
