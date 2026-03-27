package co.com.banking.fraud.config;

import co.com.banking.fraud.model.gateways.FraudAlertRepository;
import co.com.banking.fraud.model.gateways.FraudEventPublisher;
import co.com.banking.fraud.usecase.FraudDetectionUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ApplicationConfig {

    @Bean
    public FraudDetectionUseCase fraudDetectionUseCase(
            FraudAlertRepository fraudAlertRepository,
            FraudEventPublisher fraudEventPublisher) {
        return new FraudDetectionUseCase(fraudAlertRepository, fraudEventPublisher);
    }
}
