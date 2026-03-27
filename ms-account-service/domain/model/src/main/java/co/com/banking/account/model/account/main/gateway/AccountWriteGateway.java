package co.com.banking.account.model.account.main.gateway;

import co.com.banking.account.model.account.main.model.Account;
import reactor.core.publisher.Mono;

/**
 * GATEWAY de escritura — manifiesto: segregación lectura/escritura.
 * Solo operaciones que transforman o crean datos.
 */
public interface AccountWriteGateway {
    Mono<Account> save(Account account);
    Mono<Account> update(Account account);
}
