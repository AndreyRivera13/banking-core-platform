package co.com.banking.transaction.model.gateways;

import co.com.banking.transaction.model.transaction.Transaction;
import reactor.core.publisher.Mono;

/** Publisher de eventos de transacción a Kafka */
public interface TransactionEventPublisher {
    Mono<Void> publishTransactionCompleted(Transaction transaction);
    Mono<Void> publishTransactionFailed(Transaction transaction);
}
