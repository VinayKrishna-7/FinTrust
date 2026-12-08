package com.fintrust.service;

import com.fintrust.dto.NotificationEvent;
import com.fintrust.dto.NotificationResponse;
import com.fintrust.entity.Notification;
import com.fintrust.entity.User;
import com.fintrust.exception.ResourceNotFoundException;
import com.fintrust.exception.UnauthorizedAccessException;
import com.fintrust.repository.NotificationRepository;
import com.fintrust.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final KafkaTemplate<String, NotificationEvent> kafkaTemplate;
    private final boolean kafkaEnabled;
    private final String topic;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            ObjectProvider<KafkaTemplate<String, NotificationEvent>> kafkaTemplateProvider,
            @Value("${fintrust.kafka.enabled:false}") boolean kafkaEnabled,
            @Value("${fintrust.kafka.topic:fintrust-notifications}") String topic) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.kafkaTemplate = kafkaTemplateProvider.getIfAvailable();
        this.kafkaEnabled = kafkaEnabled && this.kafkaTemplate != null;
        this.topic = topic;
    }

    public void publishNotification(NotificationEvent event) {
        if (!kafkaEnabled) {
            persistNotification(event);
            return;
        }
        try {
            kafkaTemplate.send(topic, String.valueOf(event.userId()), event)
                    .whenComplete((res, ex) -> {
                        if (ex != null) {
                            log.warn("Kafka send failed, persisting notification directly: {}", ex.getMessage());
                            persistNotification(event);
                        }
                    });
        } catch (Exception ex) {
            log.warn("Kafka unavailable, persisting notification directly: {}", ex.getMessage());
            persistNotification(event);
        }
    }

    @KafkaListener(topics = "${fintrust.kafka.topic:fintrust-notifications}", groupId = "fintrust-notification-group")
    public void consumeNotification(NotificationEvent event) {
        persistNotification(event);
    }

    @Transactional
    public void persistNotification(NotificationEvent event) {
        User user = userRepository.findById(event.userId()).orElse(null);
        if (user == null) {
            return;
        }
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setTitle(event.title());
        notification.setMessage(event.message());
        notification.setNotificationType(event.notificationType());
        notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> getUserNotifications(Long userId, Pageable pageable) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(n -> new NotificationResponse(
                        n.getId(), n.getTitle(), n.getMessage(),
                        n.getNotificationType(), n.isRead(), n.getCreatedAt()
                ));
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markAsRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!notification.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Cannot modify another user's notification");
        }
        notification.setRead(true);
        notificationRepository.save(notification);
    }
}
