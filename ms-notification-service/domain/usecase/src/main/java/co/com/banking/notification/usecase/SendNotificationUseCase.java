package co.com.banking.notification.usecase;

import co.com.banking.notification.model.notification.Notification;
import co.com.banking.notification.model.gateways.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Slf4j
@RequiredArgsConstructor
public class SendNotificationUseCase {

    private final NotificationRepository notificationRepository;

    public Mono<Notification> send(String userId, String title, String body, String type) {
        return Mono.just(Notification.create(userId, title, body, type))
                .flatMap(notificationRepository::save)
                .flatMap(saved -> notificationRepository.update(saved.markAsDelivered()))
                .doOnSuccess(n -> log.info("Notificación enviada: id={}, userId={}", n.getId(), n.getUserId()))
                .subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<Notification> markAsRead(String notificationId, String userId) {
        return notificationRepository.findById(notificationId)
                .map(Notification::markAsRead)
                .flatMap(notificationRepository::update)
                .subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<Void> markAsFailed(String userId, String type) {
        return notificationRepository.findLatestByUserIdAndType(userId, type)
                .map(Notification::markAsFailed)
                .flatMap(notificationRepository::update)
                .then()
                .subscribeOn(Schedulers.boundedElastic());
    }

    public Flux<Notification> getUnreadByUser(String userId) {
        return notificationRepository.findByUserIdAndStatus(
                userId, Notification.NotificationStatus.DELIVERED)
                .subscribeOn(Schedulers.boundedElastic());
    }
}
