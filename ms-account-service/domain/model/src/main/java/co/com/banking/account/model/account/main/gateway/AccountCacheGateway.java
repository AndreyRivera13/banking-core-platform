package co.com.banking.account.model.account.main.gateway;

import co.com.banking.account.model.account.main.model.Account;
import reactor.core.publisher.Mono;
import java.time.Duration;

/**
 * GATEWAY de caché — operaciones de caché con Redis.
 * Mantiene separado del gateway de lectura por semántica diferente.
 */
public interface AccountCacheGateway {
    Mono<Account> findById(String accountId);
    Mono<Void> save(Account account, Duration ttl);
    Mono<Void> evict(String accountId);
}
