package co.com.banking.fraud.rsocket;

import co.com.banking.fraud.model.alert.FraudAlert;
import co.com.banking.fraud.usecase.FraudDetectionUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * RSOCKET ENTRY POINT — Protocolo no convencional
 *
 * RSocket es un protocolo binario sobre TCP/WebSocket con 4 modelos:
 *
 *   1. Request-Response   : cliente envía 1 → recibe 1
 *   2. Fire-and-Forget    : cliente envía 1 → no espera respuesta
 *   3. Request-Stream     : cliente envía 1 → recibe N (stream)  ← usado aquí
 *   4. Channel            : cliente envía N → recibe N (bidireccional)
 *
 * Ventajas sobre REST para fraude:
 *   - Binario (más eficiente que JSON)
 *   - Backpressure nativo (el cliente controla la velocidad)
 *   - Streaming real (no polling)
 *   - Multiplexing sobre una sola conexión TCP
 *
 * Puerto RSocket: 7084 (configurado en application.yaml)
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class FraudAlertRSocketController {

    private final FraudDetectionUseCase fraudDetectionUseCase;

    /**
     * REQUEST-STREAM: El cliente se suscribe a alertas críticas en tiempo real.
     *
     * Cliente RSocket:
     *   RSocketRequester.route("fraud.alerts.stream")
     *       .retrieveFlux(FraudAlert.class)
     *       .subscribe(alert -> handleAlert(alert));
     *
     * El servidor hace push de cada alerta crítica conforme ocurre.
     * El cliente aplica backpressure: si no puede procesar más, el servidor espera.
     */
    @MessageMapping("fraud.alerts.stream")
    public Flux<FraudAlert> streamCriticalAlerts() {
        log.info("Cliente RSocket suscrito a stream de alertas críticas");
        return fraudDetectionUseCase.streamCriticalAlerts()
                .doOnNext(alert -> log.debug("Emitiendo alerta: id={}, severity={}",
                        alert.getId(), alert.getSeverity()))
                .doOnCancel(() -> log.info("Cliente RSocket canceló la suscripción"));
    }

    /**
     * REQUEST-RESPONSE: Consultar una alerta específica.
     *
     * Más eficiente que REST para comunicación interna entre microservicios
     * porque reutiliza la conexión TCP existente (multiplexing).
     */
    @MessageMapping("fraud.alerts.get")
    public Mono<FraudAlert> getAlert(String alertId) {
        return fraudDetectionUseCase.getAlertById(alertId);
    }

    /**
     * FIRE-AND-FORGET: Reportar un falso positivo sin esperar confirmación.
     * El cliente notifica y sigue — máxima performance.
     */
    @MessageMapping("fraud.alerts.dismiss")
    public Mono<Void> dismissAlert(DismissRequest request) {
        log.info("Falso positivo reportado: alertId={}, reviewer={}",
                request.alertId(), request.reviewerId());
        return fraudDetectionUseCase.dismissAlert(request.alertId(), request.reviewerId());
    }

    /**
     * CHANNEL: Stream bidireccional para análisis en tiempo real.
     * El sistema de monitoreo envía transacciones → recibe análisis de fraude.
     * Ideal para ML pipelines o análisis de patrones en ventanas de tiempo.
     */
    @MessageMapping("fraud.analyze.channel")
    public Flux<FraudAlert> analyzeTransactionChannel(
            Flux<FraudDetectionUseCase.TransactionEvent> transactions) {
        return transactions
                .flatMap(fraudDetectionUseCase::analyzeTransaction)
                .filter(alert -> alert.getSeverity() != FraudAlert.Severity.LOW);
    }

    public record DismissRequest(String alertId, String reviewerId) {}
}
