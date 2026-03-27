package co.com.banking.notification.rabbitmq;

import co.com.banking.notification.usecase.SendNotificationUseCase;
import co.com.banking.notification.websocket.NotificationController;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RABBITMQ LISTENER + CONFIGURACIÓN AMQP
 *
 * AMQP (Advanced Message Queuing Protocol):
 *   Protocolo estándar para mensajería asíncrona.
 *   RabbitMQ implementa AMQP 0-9-1.
 *
 * Componentes AMQP:
 *   Producer  → publica a un Exchange
 *   Exchange  → enruta a colas según routing key
 *   Queue     → almacena mensajes hasta que el consumer los procese
 *   Consumer  → procesa mensajes de la cola
 *   Binding   → regla que conecta Exchange con Queue
 *
 * Diferencia Kafka vs RabbitMQ en este proyecto:
 *
 *   Kafka (ms-fraud, ms-loan):
 *     - Eventos de dominio con retención larga (días)
 *     - Múltiples consumidores independientes
 *     - Orden garantizado por partición (FIFO)
 *     - Consumer pull (jala a su ritmo → backpressure natural)
 *
 *   RabbitMQ (ms-notification):
 *     - Notificaciones punto-a-punto
 *     - Se consumen UNA VEZ y se eliminan
 *     - TTL para notificaciones caducadas
 *     - DLQ para mensajes que fallaron
 *     - Push a consumidores (servidor empuja al consumer)
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class NotificationRabbitConfig {

    private final SendNotificationUseCase sendNotificationUseCase;
    private final NotificationController notificationController;

    // ─── CONFIGURACIÓN DE EXCHANGES Y COLAS ──────────────────────────────────

    @Bean
    public TopicExchange notificationsExchange() {
        return new TopicExchange("banking.notifications.exchange", true, false);
    }

    @Bean
    public TopicExchange deadLetterExchange() {
        return new TopicExchange("banking.notifications.dlx", true, false);
    }

    @Bean
    public Queue notificationsQueue() {
        return QueueBuilder.durable("banking.notifications.queue")
                // DLQ: mensajes fallidos van aquí después de x intentos
                .withArgument("x-dead-letter-exchange", "banking.notifications.dlx")
                .withArgument("x-dead-letter-routing-key", "failed.notification")
                // TTL: notificaciones no entregadas en 1 hora se descartan
                .withArgument("x-message-ttl", 3_600_000)
                // Max length: si la cola supera 10k mensajes, descarta los más viejos
                .withArgument("x-max-length", 10_000)
                .build();
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable("banking.notifications.dlq").build();
    }

    @Bean
    public Binding notificationsBinding(Queue notificationsQueue,
                                         TopicExchange notificationsExchange) {
        // Routing key pattern: #.notification (cualquier cosa que termine en .notification)
        // Coincide con: transfer.notification, loan.notification, fraud.notification, etc.
        return BindingBuilder.bind(notificationsQueue)
                .to(notificationsExchange)
                .with("#.notification");
    }

    @Bean
    public Binding dlqBinding(Queue deadLetterQueue, TopicExchange deadLetterExchange) {
        return BindingBuilder.bind(deadLetterQueue)
                .to(deadLetterExchange)
                .with("failed.notification");
    }

    // ─── LISTENERS ───────────────────────────────────────────────────────────

    /**
     * Consume notificaciones y las entrega via WebSocket STOMP.
     *
     * Flujo completo:
     *   ms-transaction-service → RabbitMQ Exchange → Queue → este listener
     *   → SendNotificationUseCase → NotificationController → WebSocket STOMP
     *   → Cliente web/móvil recibe notificación en tiempo real
     */
    @RabbitListener(queues = "banking.notifications.queue")
    public void onNotification(NotificationMessage message) {
        log.info("RabbitMQ mensaje recibido: type={}, userId={}", message.type(), message.userId());

        sendNotificationUseCase.send(message.userId(), message.title(),
                        message.body(), message.type())
                .doOnSuccess(notification -> {
                    // Entregar via WebSocket STOMP al cliente conectado
                    notificationController.sendToUser(message.userId(), notification);
                    log.info("Notificación entregada: userId={}, id={}", message.userId(), notification.getId());
                })
                .doOnError(e -> log.error("Error entregando notificación: userId={}, error={}",
                        message.userId(), e.getMessage()))
                .subscribe();
    }

    /**
     * Dead Letter Queue: procesa mensajes que fallaron después de todos los reintentos.
     * En producción: alertar al equipo de operaciones, guardar en BD para reenvío manual.
     */
    @RabbitListener(queues = "banking.notifications.dlq")
    public void onFailedNotification(NotificationMessage message) {
        log.error("NOTIFICACIÓN FALLIDA (DLQ): userId={}, type={} — requiere atención manual",
                message.userId(), message.type());
        // En producción: guardar en BD con status FAILED para reintento manual
        sendNotificationUseCase.markAsFailed(message.userId(), message.type())
                .subscribe();
    }

    public record NotificationMessage(
        String userId,
        String title,
        String body,
        String type
    ) {}
}
