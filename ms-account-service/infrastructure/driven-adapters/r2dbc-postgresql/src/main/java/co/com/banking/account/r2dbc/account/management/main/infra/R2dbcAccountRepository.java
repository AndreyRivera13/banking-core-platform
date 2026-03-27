package co.com.banking.account.r2dbc.account.management.main.infra;

import co.com.banking.account.r2dbc.account.management.main.domain.AccountEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Spring Data R2DBC repository */
public interface R2dbcAccountRepository extends ReactiveCrudRepository<AccountEntity, String> {
    Mono<AccountEntity> findByAccountNumber(String accountNumber);
    Flux<AccountEntity> findByOwnerId(String ownerId);
    Mono<Boolean> existsByAccountNumber(String accountNumber);
}
