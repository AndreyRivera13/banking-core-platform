package co.com.banking.fraud.kafka;

import co.com.banking.fraud.usecase.FraudDetectionUseCase;
import co.com.banking.fraud.usecase.FraudDetectionUseCase.TransactionEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * KAFKA CONSUMER — Entry Point (EDA)
 *
 * Consume eventos de dominio publicados por ms-transaction-service.
 *
 * EDA (Event-Driven Architecture) — conceptos demostrados:
 *
 *   At-least-once delivery:
 *     Kafka garantiza que el mensaje llega AL MENOS UNA VEZ.
 *     Por eso usamos Acknowledgment manual — solo confirmamos cuando
 *     el procesamiento fue exitoso. Si falla, Kafka reentregará.
 *
 *   Consumer Group (groupId):
 *     Todos los pods de ms-fraud-service comparten el mismo groupId.
 *     Kafka reparte las particiones entre ellos → escala horizontal.
 *     Si hay 3 particiones y 3 pods, cada pod maneja 1 partición.
 *
 *   FIFO por partición:
 *     Dentro de una partición, los mensajes se procesan en orden FIFO.
 *     La clave del mensaje (transactionId) determina la partición →
 *     todas las transacciones de una cuenta van a la misma partición →
 *     se analizan en orden cronológico.
 *
 *   Desacoplamiento temporal:
 *     ms-fraud-service puede estar caído. Cuando vuelve, Kafka
 *     reentrega los mensajes desde el último offset confirmado.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TransactionEventConsumer {

    private final FraudDetectionUseCase fraudDetectionUseCase;

    /**
     * Analiza transacciones completadas.
     * topic "transaction.completed" → publicado por ms-transaction-service
     */
    @KafkaListener(
        topics       = "transaction.completed",
        groupId      = "fraud-detection-group",
        concurrency  = "3"   // 3 threads para las 3 particiones del topic
    )
    public void onTransactionCompleted(
            @Payload TransactionEventDto dto,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment ack) {

        log.info("Evento Kafka recibido: topic=transaction.completed, partition={}, offset={}, txId={}",
                partition, offset, dto.transactionId());

        fraudDetectionUseCase.analyzeTransaction(toEvent(dto))
                .doOnSuccess(alert -> {
                    log.info("Análisis completado: txId={}, severity={}",
                            dto.transactionId(), alert.getSeverity());
                    ack.acknowledge(); // Confirmar SOLO si el procesamiento fue exitoso
                })
                .doOnError(e -> {
                    log.error("Error analizando txId={}: {} — NO ACK, Kafka reentregará",
                            dto.transactionId(), e.getMessage());
                    // NO llamamos ack.acknowledge() → Kafka reentrega el mensaje
                })
                .subscribe();
    }

    /**
     * Escucha préstamos solicitados para análisis de riesgo de crédito fraudulento.
     * topic "loan.requested" → publicado por ms-loan-service
     */
    @KafkaListener(
        topics  = "loan.requested",
        groupId = "fraud-detection-group"
    )
    public void onLoanRequested(
            @Payload LoanEventDto dto,
            Acknowledgment ack) {

        log.info("Préstamo para análisis de fraude: loanId={}, customerId={}",
                dto.loanId(), dto.customerId());

        // Analizar si el préstamo es consistente con el historial del cliente
        fraudDetectionUseCase.analyzeLoanRequest(dto.loanId(), dto.customerId(), dto.amount())
                .doOnSuccess(v -> ack.acknowledge())
                .subscribe();
    }

    private TransactionEvent toEvent(TransactionEventDto dto) {
        return new TransactionEvent(
                dto.transactionId(), dto.accountId(), dto.amount(),
                dto.international(), dto.customerTraveling(), dto.recentTxCount()
        );
    }

    // DTOs de los eventos Kafka
    public record TransactionEventDto(
        String transactionId, String accountId,
        java.math.BigDecimal amount, boolean international,
        boolean customerTraveling, int recentTxCount
    ) {}

    public record LoanEventDto(
        String loanId, String customerId, java.math.BigDecimal amount
    ) {}
}
