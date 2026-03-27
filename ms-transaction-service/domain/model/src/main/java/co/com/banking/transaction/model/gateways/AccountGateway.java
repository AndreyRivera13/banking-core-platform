package co.com.banking.transaction.model.gateways;

import reactor.core.publisher.Mono;
import java.math.BigDecimal;

/** Gateway para operaciones de saldo en cuentas (ms-account-service) */
public interface AccountGateway {
    Mono<Void> debit(String accountId, BigDecimal amount);
    Mono<Void> credit(String accountId, BigDecimal amount);
    Mono<BigDecimal> getBalance(String accountId);
}
