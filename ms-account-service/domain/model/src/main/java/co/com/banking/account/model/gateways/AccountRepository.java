package co.com.banking.account.model.gateways;

import co.com.banking.account.model.account.main.model.Account;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Gateway legacy usado por CacheStrategyUseCase.
 * Alias de AccountReadGateway + AccountWriteGateway para compatibilidad.
 */
public interface AccountRepository {
    Mono<Account> findById(String accountId);
    Mono<Account> save(Account account);
    Mono<Account> update(Account account);
    Flux<Account> findByOwnerId(String ownerId);
}
