package co.com.banking.notification.model.gateways;

import co.com.banking.notification.model.notification.Notification;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface NotificationRepository {
    Mono<Notification> save(Notification notification);
    Mono<Notification> findById(String id);
    Mono<Notification> update(Notification notification);
    Flux<Notification> findByUserIdAndStatus(String userId, Notification.NotificationStatus status);
    Mono<Notification> findLatestByUserIdAndType(String userId, String type);
}
