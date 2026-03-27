package co.com.banking.account.r2dbc.account.info.main.application;

import co.com.banking.account.model.account.main.gateway.AccountReadGateway;
import co.com.banking.account.model.account.main.model.Account;
import co.com.banking.account.r2dbc.account.management.main.domain.AccountEntityMapper;
import co.com.banking.account.r2dbc.account.management.main.infra.R2dbcAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Adaptador de lectura — implementa AccountReadGateway con R2DBC.
 * Manifiesto: carpeta info/main/application (lectura separada de escritura).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccountReadAdapter implements AccountReadGateway {

    private final R2dbcAccountRepository repository;
    private final AccountEntityMapper mapper;

    @Override
    public Mono<Account> findById(String accountId) {
        return repository.findById(accountId).map(mapper::toDomain);
    }

    @Override
    public Mono<Account> findByAccountNumber(String accountNumber) {
        return repository.findByAccountNumber(accountNumber).map(mapper::toDomain);
    }

    @Override
    public Flux<Account> findByOwnerId(String ownerId) {
        return repository.findByOwnerId(ownerId).map(mapper::toDomain);
    }

    @Override
    public Mono<Boolean> existsByAccountNumber(String accountNumber) {
        return repository.existsByAccountNumber(accountNumber);
    }
}
