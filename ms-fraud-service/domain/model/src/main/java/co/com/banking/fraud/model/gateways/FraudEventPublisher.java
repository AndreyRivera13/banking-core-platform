package co.com.banking.fraud.model.gateways;

import co.com.banking.fraud.model.alert.FraudAlert;
import reactor.core.publisher.Mono;

import java.util.function.Consumer;

public interface FraudEventPublisher {
    Mono<Void> publishCriticalAlert(FraudAlert alert);
    Mono<Void> publishAlertResolved(FraudAlert alert);
    void subscribeToCriticalAlerts(Consumer<FraudAlert> subscriber);
}
