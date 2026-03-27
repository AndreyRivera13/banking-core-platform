package co.com.banking.account.r2dbc.account.management.main.application;

import co.com.banking.account.model.account.main.gateway.AccountWriteGateway;
import co.com.banking.account.model.account.main.model.Account;
import co.com.banking.account.r2dbc.account.management.main.domain.AccountEntity;
import co.com.banking.account.r2dbc.account.management.main.domain.AccountEntityMapper;
import co.com.banking.account.r2dbc.account.management.main.infra.R2dbcAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Adaptador de escritura — implementa AccountWriteGateway con R2DBC.
 * Manifiesto: carpeta management/main/application.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccountWriteAdapter implements AccountWriteGateway {

    private final R2dbcAccountRepository repository;
    private final AccountEntityMapper mapper;

    @Override
    public Mono<Account> save(Account account) {
        return repository.save(mapper.toEntity(account))
                .map(mapper::toDomain)
                .doOnSuccess(a -> log.debug("Cuenta persistida: id={}", a.getId()));
    }

    @Override
    public Mono<Account> update(Account account) {
        return repository.save(mapper.toEntity(account))
                .map(mapper::toDomain)
                .doOnSuccess(a -> log.debug("Cuenta actualizada: id={}", a.getId()));
    }
}
