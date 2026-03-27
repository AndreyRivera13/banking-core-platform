package co.com.banking.transaction.jpa;

import co.com.banking.transaction.model.gateways.TransactionRepository;
import co.com.banking.transaction.model.transaction.Transaction;
import co.com.banking.transaction.model.transaction.TransactionStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
@RequiredArgsConstructor
public class TransactionRepositoryAdapter implements TransactionRepository {

    private final JpaTransactionRepository jpaRepo;

    @Override
    public Mono<Transaction> save(Transaction tx) {
        return Mono.fromCallable(() -> jpaRepo.save(toEntity(tx)))
                .map(this::toDomain)
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Transaction> update(Transaction tx) {
        return Mono.fromCallable(() -> jpaRepo.save(toEntity(tx)))
                .map(this::toDomain)
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Transaction> findById(String id) {
        return Mono.fromCallable(() -> jpaRepo.findById(id).orElse(null))
                .map(this::toDomain)
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Flux<Transaction> findBySourceAccountId(String accountId) {
        return Flux.fromIterable(jpaRepo.findBySourceAccountId(accountId))
                .map(this::toDomain)
                .subscribeOn(Schedulers.boundedElastic());
    }

    private TransactionJpaEntity toEntity(Transaction tx) {
        return TransactionJpaEntity.builder()
                .id(tx.getId()).sourceAccountId(tx.getSourceAccountId())
                .targetAccountId(tx.getTargetAccountId()).amount(tx.getAmount())
                .description(tx.getDescription()).status(tx.getStatus().name())
                .failureReason(tx.getFailureReason()).createdAt(tx.getCreatedAt())
                .completedAt(tx.getCompletedAt()).build();
    }

    private Transaction toDomain(TransactionJpaEntity e) {
        return Transaction.builder()
                .id(e.getId()).sourceAccountId(e.getSourceAccountId())
                .targetAccountId(e.getTargetAccountId()).amount(e.getAmount())
                .description(e.getDescription())
                .status(TransactionStatus.valueOf(e.getStatus()))
                .failureReason(e.getFailureReason()).createdAt(e.getCreatedAt())
                .completedAt(e.getCompletedAt()).build();
    }
}
