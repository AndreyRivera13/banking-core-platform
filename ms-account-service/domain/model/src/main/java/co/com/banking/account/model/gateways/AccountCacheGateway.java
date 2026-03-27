package co.com.banking.account.model.gateways;

import co.com.banking.account.model.account.main.model.Account;
import reactor.core.publisher.Mono;
import java.time.Duration;

/** Gateway de caché (legacy) — compatible con CacheStrategyUseCase */
public interface AccountCacheGateway {
    Mono<Account> findById(String accountId);
    Mono<Void> save(Account account, Duration ttl);
    Mono<Void> evict(String accountId);
}
