package co.com.banking.fraud.usecase;

import co.com.banking.fraud.model.alert.FraudAlert;
import co.com.banking.fraud.model.alert.FraudAlert.Severity;
import co.com.banking.fraud.model.gateways.FraudAlertRepository;
import co.com.banking.fraud.model.gateways.FraudEventPublisher;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedList;
import java.util.Queue;
import java.util.concurrent.PriorityBlockingQueue;

/**
 * USE CASE — Detección y gestión de fraude bancario
 *
 * Demuestra LIFO y FIFO con justificación de negocio real:
 *
 *   FIFO (Queue) — Revisión normal:
 *     Las transacciones sospechosas se revisan en orden de llegada.
 *     Justo: la primera en llegar, la primera en ser revisada.
 *     Implementación: LinkedList como Queue (offer/poll)
 *
 *   LIFO (Stack/Deque) — Fraude crítico:
 *     Una alerta crítica reciente es MÁS urgente que una antigua.
 *     Si hay una tarjeta clonada activa, la transacción más reciente
 *     puede detener el daño en curso.
 *     Implementación: ArrayDeque como Stack (push/pop)
 *
 *   PriorityQueue — Revisión por nivel:
 *     Combina urgencia (Severity) con timestamp.
 *     Implementación: PriorityBlockingQueue (thread-safe)
 */
@Slf4j
public class FraudDetectionUseCase {

    private final FraudAlertRepository alertRepository;
    private final FraudEventPublisher eventPublisher;

    // ─── FIFO: Revisión normal — orden de llegada ─────────────────────────────
    // LinkedList implementa Queue → offer() agrega al final, poll() saca del frente
    private final Queue<FraudAlert> normalReviewQueue = new LinkedList<>();

    // ─── LIFO: Fraude crítico — más reciente primero ──────────────────────────
    // ArrayDeque como stack → push() agrega al tope, pop() saca del tope
    private final Deque<FraudAlert> criticalStack = new ArrayDeque<>();

    // ─── Priority Queue: ordenado por severidad ───────────────────────────────
    // Thread-safe para consumidores concurrentes
    private final PriorityBlockingQueue<FraudAlert> priorityQueue =
            new PriorityBlockingQueue<>(100,
                    (a, b) -> b.getSeverity().ordinal() - a.getSeverity().ordinal());

    public FraudDetectionUseCase(FraudAlertRepository alertRepository,
                                  FraudEventPublisher eventPublisher) {
        this.alertRepository = alertRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Analizar una transacción entrante en busca de patrones de fraude.
     * Consume el evento Kafka de ms-transaction-service.
     */
    public Mono<FraudAlert> analyzeTransaction(TransactionEvent event) {
        return Mono.fromCallable(() -> detectFraudPatterns(event))
                .flatMap(alert ->
                    alertRepository.save(alert)
                            .flatMap(saved -> enqueueAlert(saved).thenReturn(saved))
                            .flatMap(saved ->
                                saved.getSeverity() == Severity.CRITICAL
                                    ? eventPublisher.publishCriticalAlert(saved).thenReturn(saved)
                                    : Mono.just(saved)
                            )
                )
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * ENQUEUE: Decide la cola según la severidad.
     *
     * CRITICAL → LIFO (Stack): más urgente = más reciente
     * HIGH, MEDIUM, LOW → FIFO (Queue): orden de llegada
     */
    public Mono<Void> enqueueAlert(FraudAlert alert) {
        return Mono.fromRunnable(() -> {
            priorityQueue.offer(alert); // Siempre va a la priority queue

            if (alert.getSeverity() == Severity.CRITICAL) {
                // LIFO: push al tope de la pila
                // Una alerta crítica reciente desplaza a las anteriores
                criticalStack.push(alert);
                log.warn("FRAUDE CRÍTICO encolado (LIFO): txId={}, tipo={}",
                        alert.getTransactionId(), alert.getFraudType());
            } else {
                // FIFO: offer al final de la cola
                // Revisión justa en orden de llegada
                normalReviewQueue.offer(alert);
                log.info("Alerta normal encolada (FIFO): txId={}, severity={}",
                        alert.getTransactionId(), alert.getSeverity());
            }
        });
    }

    /**
     * DEQUEUE: Prioridad al fraude crítico (LIFO), luego normal (FIFO).
     *
     * Orden de atención:
     *   1. Primero agota la pila crítica (LIFO)
     *   2. Luego atiende la cola normal (FIFO)
     */
    public Mono<FraudAlert> dequeueNextAlert() {
        return Mono.fromCallable(() -> {
            if (!criticalStack.isEmpty()) {
                FraudAlert alert = criticalStack.pop(); // LIFO: saca del tope
                log.info("Procesando alerta CRÍTICA (LIFO): id={}", alert.getId());
                return alert;
            }
            if (!normalReviewQueue.isEmpty()) {
                FraudAlert alert = normalReviewQueue.poll(); // FIFO: saca del frente
                log.info("Procesando alerta normal (FIFO): id={}", alert.getId());
                return alert;
            }
            return null;
        });
    }

    /**
     * Stream reactivo de alertas via RSocket.
     * Flux infinito que emite alertas conforme llegan.
     */
    public Flux<FraudAlert> streamCriticalAlerts() {
        return alertRepository.findBySeverityOrderByCreatedAtDesc(Severity.CRITICAL)
                .concatWith(
                    // Flux.interval simula nuevas alertas en tiempo real
                    Flux.create(sink ->
                        eventPublisher.subscribeToCriticalAlerts(sink::next)
                    )
                )
                .subscribeOn(Schedulers.boundedElastic());
    }

    // ─── Detección de patrones ────────────────────────────────────────────────

    private FraudAlert detectFraudPatterns(TransactionEvent event) {
        Severity severity = Severity.LOW;
        String fraudType = "NONE";

        // Regla 1: Monto inusualmente alto
        if (event.getAmount().compareTo(java.math.BigDecimal.valueOf(10_000_000)) > 0) {
            severity = Severity.HIGH;
            fraudType = "HIGH_AMOUNT";
        }

        // Regla 2: Transacción fuera del país
        if (event.isInternational() && !event.isCustomerTraveling()) {
            severity = Severity.CRITICAL;
            fraudType = "INTERNATIONAL_ANOMALY";
        }

        // Regla 3: Múltiples transacciones en minutos
        if (event.getRecentTxCount() > 10) {
            severity = Severity.CRITICAL;
            fraudType = "VELOCITY_FRAUD";
        }

        return FraudAlert.create(event.getTransactionId(), event.getAccountId(),
                                  severity, fraudType, event.getAmount());
    }

    // Inner record para el evento recibido desde Kafka
    public record TransactionEvent(
        String transactionId,
        String accountId,
        java.math.BigDecimal amount,
        boolean international,
        boolean customerTraveling,
        int recentTxCount
    ) {}
}
