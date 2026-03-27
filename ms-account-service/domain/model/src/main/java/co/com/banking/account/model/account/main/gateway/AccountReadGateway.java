package co.com.banking.account.model.account.main.gateway;

import co.com.banking.account.model.account.main.model.Account;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * GATEWAY de lectura — manifiesto: segregación lectura/escritura.
 * Solo operaciones de consulta/búsqueda/validación.
 */
public interface AccountReadGateway {
    Mono<Account> findById(String accountId);
    Mono<Account> findByAccountNumber(String accountNumber);
    Flux<Account> findByOwnerId(String ownerId);
    Mono<Boolean> existsByAccountNumber(String accountNumber);
}
