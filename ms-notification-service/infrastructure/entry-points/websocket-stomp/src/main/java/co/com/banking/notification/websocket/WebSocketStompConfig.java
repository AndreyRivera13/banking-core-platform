package co.com.banking.notification.websocket;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WEBSOCKET + STOMP — Configuración del protocolo
 *
 * STOMP (Simple Text Oriented Messaging Protocol) es un protocolo de
 * mensajería que corre SOBRE WebSocket. Estructura de los frames STOMP:
 *
 * Frame CONNECT (cliente → servidor al conectarse):
 *   CONNECT
 *   accept-version:1.2
 *   heart-beat:10000,10000
 *   Authorization:Bearer <jwt>
 *   ^@
 *
 * Frame SUBSCRIBE (cliente → servidor para suscribirse a un topic):
 *   SUBSCRIBE
 *   id:sub-0
 *   destination:/topic/notifications/user123
 *   ^@
 *
 * Frame MESSAGE (servidor → cliente al enviar notificación):
 *   MESSAGE
 *   destination:/topic/notifications/user123
 *   content-type:application/json
 *   subscription:sub-0
 *   message-id:msg-001
 *
 *   {"title":"Transferencia exitosa","body":"Se acreditaron $500,000 COP","type":"TRANSFER"}
 *   ^@
 *
 * Frame DISCONNECT (cliente → servidor al cerrar sesión):
 *   DISCONNECT
 *   receipt:77
 *   ^@
 *
 * Diferencia WebSocket vs STOMP:
 *   WebSocket: canal TCP bidireccional crudo (bytes)
 *   STOMP:     protocolo de mensajería con topics, subscripciones y frames
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketStompConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Endpoint de handshake WebSocket
        registry.addEndpoint("/ws-banking")
                .setAllowedOriginPatterns("*")
                .withSockJS(); // Fallback para browsers sin WebSocket nativo
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // /topic → broadcast (1 a muchos)
        // /queue → unicast (1 a 1, específico por usuario)
        registry.enableSimpleBroker("/topic", "/queue");

        // Prefijo para mensajes que llegan al servidor (cliente → servidor)
        registry.setApplicationDestinationPrefixes("/app");

        // Prefijo para mensajes usuario-específicos
        registry.setUserDestinationPrefix("/user");
    }
}
