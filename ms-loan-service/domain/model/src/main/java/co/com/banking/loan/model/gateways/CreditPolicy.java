package co.com.banking.loan.model.gateways;

import co.com.banking.loan.model.loan.Loan;
import co.com.banking.loan.model.vo.InterestRate;
import reactor.core.publisher.Mono;

/**
 * STRATEGY PATTERN (GoF Comportamental) — Puerto de dominio
 *
 * Define el contrato para las políticas de crédito.
 * Distintas implementaciones pueden aplicar criterios diferentes:
 *   - StandardCreditPolicy   : criterios generales
 *   - PremiumCreditPolicy    : para clientes con score > 750
 *   - MicroLoanCreditPolicy  : para montos pequeños
 *
 * El dominio no conoce qué política se usa — depende de la configuración
 * de la aplicación (Dependency Injection en ApplicationConfig).
 */
public interface CreditPolicy {
    /**
     * Evalúa si el préstamo es aprobable según esta política.
     * @return Mono<InterestRate> si aprueba, Mono.error si rechaza
     */
    Mono<InterestRate> evaluate(Loan loan);

    /**
     * Nombre de la política (para auditoría y logging)
     */
    String getPolicyName();
}
