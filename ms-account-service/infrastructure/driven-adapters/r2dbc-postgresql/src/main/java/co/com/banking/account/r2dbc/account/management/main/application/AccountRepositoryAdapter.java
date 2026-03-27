package co.com.banking.account.r2dbc.account.management.main.application;

import co.com.banking.account.model.account.main.model.Account;
import co.com.banking.account.model.gateways.AccountRepository;
import co.com.banking.account.r2dbc.account.management.main.domain.AccountEntityMapper;
import co.com.banking.account.r2dbc.account.management.main.infra.R2dbcAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Adaptador legacy — implementa AccountRepository usado por CacheStrategyUseCase.
 */
@Component
@RequiredArgsConstructor
public class AccountRepositoryAdapter implements AccountRepository {

    private final R2dbcAccountRepository repository;
    private final AccountEntityMapper mapper;

    @Override public Mono<Account> findById(String accountId) {
        return repository.findById(accountId).map(mapper::toDomain);
    }
    @Override public Mono<Account> save(Account account) {
        return repository.save(mapper.toEntity(account)).map(mapper::toDomain);
    }
    @Override public Mono<Account> update(Account account) {
        return repository.save(mapper.toEntity(account)).map(mapper::toDomain);
    }
    @Override public Flux<Account> findByOwnerId(String ownerId) {
        return repository.findByOwnerId(ownerId).map(mapper::toDomain);
    }
}
