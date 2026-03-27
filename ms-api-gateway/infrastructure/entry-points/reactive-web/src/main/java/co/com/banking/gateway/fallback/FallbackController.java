package co.com.banking.gateway.fallback;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * FALLBACK CONTROLLER — Respuestas cuando el CircuitBreaker está OPEN
 *
 * Estados del Circuit Breaker (Resilience4j):
 *
 *   CLOSED  → Normal: todas las peticiones pasan al servicio
 *   OPEN    → Fallo: todas las peticiones fallan RÁPIDO (sin esperar timeout)
 *             → este controller responde en su lugar
 *   HALF-OPEN → Prueba: deja pasar algunas peticiones para ver si el servicio se recuperó
 *
 * Ventaja sobre timeout simple:
 *   Sin CB: espera 30s de timeout por petición → recursos bloqueados
 *   Con CB: falla en <1ms cuando está OPEN → recursos liberados inmediatamente
 */
@Slf4j
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @GetMapping("/account")
    public Mono<ResponseEntity<Map<String, Object>>> accountFallback() {
        log.warn("CircuitBreaker OPEN: ms-account-service no disponible");
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(buildFallbackResponse(
                    "El servicio de cuentas no está disponible en este momento. " +
                    "Por favor intente nuevamente en unos minutos.",
                    "ACCOUNT_SERVICE_UNAVAILABLE"
                )));
    }

    @GetMapping("/transaction")
    public Mono<ResponseEntity<Map<String, Object>>> transactionFallback() {
        log.warn("CircuitBreaker OPEN: ms-transaction-service no disponible");
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(buildFallbackResponse(
                    "El servicio de transacciones no está disponible. " +
                    "Su solicitud NO fue procesada. Intente nuevamente.",
                    "TRANSACTION_SERVICE_UNAVAILABLE"
                )));
    }

    @GetMapping("/loan")
    public Mono<ResponseEntity<Map<String, Object>>> loanFallback() {
        log.warn("CircuitBreaker OPEN: ms-loan-service no disponible");
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(buildFallbackResponse(
                    "El servicio de préstamos no está disponible temporalmente.",
                    "LOAN_SERVICE_UNAVAILABLE"
                )));
    }

    @GetMapping("/notification")
    public Mono<ResponseEntity<Map<String, Object>>> notificationFallback() {
        log.warn("CircuitBreaker OPEN: ms-notification-service no disponible");
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(buildFallbackResponse(
                    "Las notificaciones están temporalmente suspendidas.",
                    "NOTIFICATION_SERVICE_UNAVAILABLE"
                )));
    }

    private Map<String, Object> buildFallbackResponse(String message, String code) {
        return Map.of(
            "status",    "SERVICE_UNAVAILABLE",
            "code",      code,
            "message",   message,
            "timestamp", LocalDateTime.now().toString(),
            "retryAfter", "30s"
        );
    }
}
