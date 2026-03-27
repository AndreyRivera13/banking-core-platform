package co.com.banking.account.redis.account.management.main.application;

import co.com.banking.account.model.account.main.model.Account;
import co.com.banking.account.model.account.main.gateway.AccountCacheGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.time.Duration;

/**
 * Adaptador de caché con Redis — implementa AccountCacheGateway.
 * Patrón Cache-Aside: la app gestiona el caché directamente.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccountCacheAdapter
        implements AccountCacheGateway,
                   co.com.banking.account.model.gateways.AccountCacheGateway {

    private static final String KEY_PREFIX = "account:";

    private final ReactiveRedisTemplate<String, Account> redisTemplate;

    @Override
    public Mono<Account> findById(String accountId) {
        return redisTemplate.opsForValue()
                .get(KEY_PREFIX + accountId)
                .doOnNext(a -> log.debug("Cache HIT: accountId={}", accountId))
                .doOnSuccess(a -> { if (a == null) log.debug("Cache MISS: accountId={}", accountId); });
    }

    @Override
    public Mono<Void> save(Account account, Duration ttl) {
        return redisTemplate.opsForValue()
                .set(KEY_PREFIX + account.getId(), account, ttl)
                .then()
                .doOnSuccess(v -> log.debug("Cache SET: accountId={}, ttl={}", account.getId(), ttl));
    }

    @Override
    public Mono<Void> evict(String accountId) {
        return redisTemplate.delete(KEY_PREFIX + accountId)
                .then()
                .doOnSuccess(v -> log.debug("Cache EVICT: accountId={}", accountId));
    }
}
