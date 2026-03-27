package co.com.banking.loan.config;

import co.com.banking.loan.kafka.KafkaLoanEventPublisher;
import co.com.banking.loan.model.gateways.CreditPolicy;
import co.com.banking.loan.model.gateways.LoanEventPublisher;
import co.com.banking.loan.model.gateways.LoanRepository;
import co.com.banking.loan.r2dbc.LoanRepositoryAdapter;
import co.com.banking.loan.r2dbc.StandardCreditPolicy;
import co.com.banking.loan.usecase.CalculateInstallmentsUseCase;
import co.com.banking.loan.usecase.RequestLoanUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * WIRING DE DEPENDENCIAS — Dependency Inversion Principle
 *
 * Aquí se conecta el dominio con la infraestructura.
 * El dominio solo conoce interfaces (ports).
 * Spring inyecta las implementaciones concretas (adapters).
 *
 * Si mañana quiero cambiar PostgreSQL por Oracle:
 *   - Creo OracleLoanRepositoryAdapter que implementa LoanRepository
 *   - Cambio loanRepository() para retornar el nuevo adapter
 *   - No toco nada del dominio ni los usecases
 */
@Configuration
public class ApplicationConfig {

    /**
     * STRATEGY Pattern: inyectar la política de crédito activa.
     * Para cambiar a PremiumCreditPolicy, solo cambio este bean.
     */
    @Bean
    public CreditPolicy creditPolicy() {
        return new StandardCreditPolicy();
    }

    @Bean
    public RequestLoanUseCase requestLoanUseCase(
            LoanRepository loanRepository,
            CreditPolicy creditPolicy,
            LoanEventPublisher loanEventPublisher) {
        return new RequestLoanUseCase(loanRepository, creditPolicy, loanEventPublisher);
    }

    @Bean
    public CalculateInstallmentsUseCase calculateInstallmentsUseCase() {
        return new CalculateInstallmentsUseCase();
    }
}
