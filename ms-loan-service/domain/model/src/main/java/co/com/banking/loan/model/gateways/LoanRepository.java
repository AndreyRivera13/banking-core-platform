package co.com.banking.loan.model.gateways;

import co.com.banking.loan.model.loan.Loan;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * PORT (Puerto de salida) — Arquitectura Hexagonal
 *
 * El dominio define QUÉ necesita, no CÓMO se implementa.
 * La infraestructura implementa este contrato (Adapter).
 *
 * La regla de dependencia se respeta:
 *   Infrastructure → Domain (nunca al revés)
 */
public interface LoanRepository {
    Mono<Loan> save(Loan loan);
    Mono<Loan> findById(String id);
    Flux<Loan> findByCustomerId(String customerId);
    Mono<Loan> update(Loan loan);
    Mono<Boolean> existsByCustomerIdAndStatusIn(String customerId, java.util.List<String> statuses);
}
