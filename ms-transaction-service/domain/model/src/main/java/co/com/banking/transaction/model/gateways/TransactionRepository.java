package co.com.banking.transaction.model.gateways;

import co.com.banking.transaction.model.transaction.Transaction;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Gateway de escritura de transacciones */
public interface TransactionRepository {
    Mono<Transaction> save(Transaction transaction);
    Mono<Transaction> update(Transaction transaction);
    Mono<Transaction> findById(String id);
    Flux<Transaction> findBySourceAccountId(String accountId);
}
