package com.fintrust.dto;

import com.fintrust.entity.NotificationType;

public record NotificationEvent(
    Long userId,
    String title,
    String message,
    NotificationType notificationType
) {}
