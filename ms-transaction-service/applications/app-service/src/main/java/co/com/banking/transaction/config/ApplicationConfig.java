package co.com.banking.transaction.config;

import co.com.banking.transaction.model.gateways.AccountGateway;
import co.com.banking.transaction.model.gateways.TransactionRepository;
import co.com.banking.transaction.usecase.ExecuteTransferUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ApplicationConfig {

    @Bean
    public ExecuteTransferUseCase executeTransferUseCase(
            TransactionRepository transactionRepository,
            AccountGateway accountGateway) {
        return new ExecuteTransferUseCase(transactionRepository, accountGateway);
    }
}
