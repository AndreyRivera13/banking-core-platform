package co.com.banking.loan.kafka;

import co.com.banking.loan.model.gateways.LoanEventPublisher;
import co.com.banking.loan.model.loan.Loan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.reactive.ReactiveKafkaProducerTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * ADAPTER (Driven) — Implementa LoanEventPublisher vía Kafka
 *
 * OBSERVER Pattern: el dominio publica eventos sin conocer
 * quiénes son los consumidores (ms-fraud-service, ms-notification-service).
 *
 * Topics:
 *   - loan.requested  → consumido por ms-fraud-service (análisis de riesgo)
 *   - loan.approved   → consumido por ms-notification-service (alerta al cliente)
 *   - loan.rejected   → consumido por ms-notification-service
 *   - loan.disbursed  → consumido por ms-account-service (acreditar fondos)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KafkaLoanEventPublisher implements LoanEventPublisher {

    private static final String TOPIC_REQUESTED = "loan.requested";
    private static final String TOPIC_APPROVED  = "loan.approved";
    private static final String TOPIC_REJECTED  = "loan.rejected";
    private static final String TOPIC_DISBURSED = "loan.disbursed";

    private final ReactiveKafkaProducerTemplate<String, LoanEvent> kafkaTemplate;

    @Override
    public Mono<Void> publishLoanRequested(Loan loan) {
        return publish(TOPIC_REQUESTED, loan);
    }

    @Override
    public Mono<Void> publishLoanApproved(Loan loan) {
        return publish(TOPIC_APPROVED, loan);
    }

    @Override
    public Mono<Void> publishLoanRejected(Loan loan) {
        return publish(TOPIC_REJECTED, loan);
    }

    @Override
    public Mono<Void> publishLoanDisbursed(Loan loan) {
        return publish(TOPIC_DISBURSED, loan);
    }

    private Mono<Void> publish(String topic, Loan loan) {
        LoanEvent event = LoanEvent.from(loan);
        return kafkaTemplate.send(topic, loan.getId(), event)
                .doOnSuccess(result -> log.info(
                    "Evento publicado: topic={}, loanId={}, offset={}",
                    topic, loan.getId(), result.recordMetadata().offset()))
                .doOnError(e -> log.error(
                    "Error publicando evento: topic={}, loanId={}: {}",
                    topic, loan.getId(), e.getMessage()))
                .then()
                .subscribeOn(Schedulers.boundedElastic());
    }
}
