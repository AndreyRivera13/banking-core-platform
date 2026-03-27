package co.com.banking.loan.model.gateways;

import co.com.banking.loan.model.loan.Loan;
import reactor.core.publisher.Mono;

/**
 * PORT de salida para publicación de eventos de dominio.
 * Implementado por kafka-publisher en infrastructure/driven-adapters.
 *
 * OBSERVER PATTERN (GoF Comportamental):
 * El dominio publica eventos sin conocer quién los consume.
 * Los consumidores (ms-fraud-service, ms-notification-service) se suscriben.
 */
public interface LoanEventPublisher {
    Mono<Void> publishLoanRequested(Loan loan);
    Mono<Void> publishLoanApproved(Loan loan);
    Mono<Void> publishLoanRejected(Loan loan);
    Mono<Void> publishLoanDisbursed(Loan loan);
}
