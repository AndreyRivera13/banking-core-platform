package co.com.banking.notification.websocket;

import co.com.banking.notification.model.notification.Notification;
import co.com.banking.notification.usecase.SendNotificationUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import reactor.core.publisher.Mono;

/**
 * STOMP CONTROLLER — Envío de notificaciones en tiempo real
 *
 * SimpMessagingTemplate permite enviar mensajes STOMP desde el servidor
 * hacia clientes conectados por WebSocket.
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class NotificationController {

    private final SimpMessagingTemplate messagingTemplate;
    private final SendNotificationUseCase sendNotificationUseCase;

    /**
     * UNICAST: Envío a un usuario específico.
     * destination: /queue/notifications  (prefijo /user/ se añade automáticamente)
     * Solo el usuario con ese userId recibe el mensaje.
     *
     * Frame MESSAGE generado:
     *   MESSAGE
     *   destination:/user/user123/queue/notifications
     *   {"title":"Transferencia recibida","body":"$500,000 COP acreditados","type":"CREDIT"}
     */
    public void sendToUser(String userId, Notification notification) {
        log.info("STOMP unicast → userId={}, type={}", userId, notification.getType());
        messagingTemplate.convertAndSendToUser(
                userId,
                "/queue/notifications",
                notification
        );
    }

    /**
     * BROADCAST: Envío a todos los usuarios suscritos al topic.
     * Usado para alertas del sistema, mantenimientos, etc.
     *
     * Frame MESSAGE generado:
     *   MESSAGE
     *   destination:/topic/system-alerts
     *   {"title":"Mantenimiento programado","body":"El sistema estará en mantenimiento..."}
     */
    public void broadcastSystemAlert(Notification notification) {
        log.info("STOMP broadcast → /topic/system-alerts, title={}", notification.getTitle());
        messagingTemplate.convertAndSend("/topic/system-alerts", notification);
    }

    /**
     * Recibe confirmación de lectura del cliente (cliente → servidor).
     * @MessageMapping("/notifications/read") + @SendTo para reenviar ACK
     */
    @MessageMapping("/notifications/read")
    @SendTo("/topic/notifications/read-receipts")
    public Mono<ReadReceiptResponse> markAsRead(ReadReceiptRequest request) {
        log.debug("Notificación marcada como leída: id={}, userId={}",
                request.notificationId(), request.userId());
        return sendNotificationUseCase.markAsRead(request.notificationId(), request.userId())
                .map(n -> new ReadReceiptResponse(n.getId(), "READ", n.getUpdatedAt().toString()));
    }

    public record ReadReceiptRequest(String notificationId, String userId) {}
    public record ReadReceiptResponse(String notificationId, String status, String readAt) {}
}
