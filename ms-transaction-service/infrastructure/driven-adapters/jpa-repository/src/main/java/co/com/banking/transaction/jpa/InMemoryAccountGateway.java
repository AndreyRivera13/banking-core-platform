package co.com.banking.transaction.jpa;

import co.com.banking.transaction.model.gateways.AccountGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementación in-memory del AccountGateway.
 * En producción, este adaptador haría llamadas HTTP a ms-account-service.
 */
@Slf4j
@Component
public class InMemoryAccountGateway implements AccountGateway {

    // Simula saldos — en prod sería un RestClient a ms-account-service
    private final Map<String, BigDecimal> balances = new ConcurrentHashMap<>();

    @Override
    public Mono<Void> debit(String accountId, BigDecimal amount) {
        return Mono.fromRunnable(() -> {
            BigDecimal current = balances.getOrDefault(accountId, new BigDecimal("10000.00"));
            if (current.compareTo(amount) < 0) {
                throw new RuntimeException("Fondos insuficientes");
            }
            balances.put(accountId, current.subtract(amount));
            log.info("Débito: accountId={}, amount={}, newBalance={}", accountId, amount, balances.get(accountId));
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<Void> credit(String accountId, BigDecimal amount) {
        return Mono.fromRunnable(() -> {
            BigDecimal current = balances.getOrDefault(accountId, new BigDecimal("10000.00"));
            balances.put(accountId, current.add(amount));
            log.info("Crédito: accountId={}, amount={}, newBalance={}", accountId, amount, balances.get(accountId));
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<BigDecimal> getBalance(String accountId) {
        return Mono.just(balances.getOrDefault(accountId, new BigDecimal("10000.00")));
    }
}
