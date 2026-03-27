package co.com.banking.notification.model.notification;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder(toBuilder = true)
public class Notification {

    private final String id;
    private final String userId;
    private final String title;
    private final String body;
    private final String type;
    private final NotificationStatus status;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public static Notification create(String userId, String title, String body, String type) {
        return Notification.builder()
                .id(UUID.randomUUID().toString())
                .userId(userId)
                .title(title)
                .body(body)
                .type(type)
                .status(NotificationStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    public Notification markAsDelivered() {
        return this.toBuilder()
                .status(NotificationStatus.DELIVERED)
                .updatedAt(LocalDateTime.now())
                .build();
    }

    public Notification markAsRead() {
        return this.toBuilder()
                .status(NotificationStatus.READ)
                .updatedAt(LocalDateTime.now())
                .build();
    }

    public Notification markAsFailed() {
        return this.toBuilder()
                .status(NotificationStatus.FAILED)
                .updatedAt(LocalDateTime.now())
                .build();
    }

    public enum NotificationStatus { PENDING, DELIVERED, READ, FAILED }
}
