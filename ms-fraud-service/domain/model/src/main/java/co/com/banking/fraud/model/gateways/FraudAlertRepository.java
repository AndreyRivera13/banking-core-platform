package co.com.banking.fraud.model.gateways;

import co.com.banking.fraud.model.alert.FraudAlert;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface FraudAlertRepository {
    Mono<FraudAlert> save(FraudAlert alert);
    Mono<FraudAlert> findById(String id);
    Flux<FraudAlert> findByAccountId(String accountId);
    Flux<FraudAlert> findBySeverityOrderByCreatedAtDesc(FraudAlert.Severity severity);
    Mono<FraudAlert> update(FraudAlert alert);
}
