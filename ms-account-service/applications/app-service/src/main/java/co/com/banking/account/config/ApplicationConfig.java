package co.com.banking.account.config;

import co.com.banking.account.model.account.main.gateway.AccountCacheGateway;
import co.com.banking.account.model.account.main.gateway.AccountReadGateway;
import co.com.banking.account.model.account.main.gateway.AccountWriteGateway;
import co.com.banking.account.model.gateways.AccountRepository;
import co.com.banking.account.usecase.CacheStrategyUseCase;
import co.com.banking.account.usecase.account.info.main.FindAccountUseCase;
import co.com.banking.account.usecase.account.management.main.CreateAccountUseCase;
import co.com.banking.account.usecase.account.management.main.UpdateBalanceUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * WIRING DE DEPENDENCIAS — ApplicationConfig.
 * Manifiesto: capa application, conecta dominio con infraestructura.
 * Principio DIP: el dominio solo conoce interfaces (ports), Spring inyecta adapters.
 */
@Configuration
public class ApplicationConfig {

    @Bean
    public CreateAccountUseCase createAccountUseCase(
            AccountReadGateway accountReadGateway,
            AccountWriteGateway accountWriteGateway) {
        return new CreateAccountUseCase(accountReadGateway, accountWriteGateway);
    }

    @Bean
    public UpdateBalanceUseCase updateBalanceUseCase(
            AccountReadGateway accountReadGateway,
            AccountWriteGateway accountWriteGateway) {
        return new UpdateBalanceUseCase(accountReadGateway, accountWriteGateway);
    }

    @Bean
    public FindAccountUseCase findAccountUseCase(AccountReadGateway accountReadGateway) {
        return new FindAccountUseCase(accountReadGateway);
    }

    @Bean
    public CacheStrategyUseCase cacheStrategyUseCase(
            AccountRepository accountRepository,
            co.com.banking.account.model.gateways.AccountCacheGateway cacheGateway) {
        return new CacheStrategyUseCase(accountRepository, cacheGateway);
    }
}
