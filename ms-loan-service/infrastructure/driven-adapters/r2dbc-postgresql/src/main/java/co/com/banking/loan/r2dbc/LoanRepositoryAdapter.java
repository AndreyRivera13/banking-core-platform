package co.com.banking.loan.r2dbc;

import co.com.banking.loan.model.gateways.LoanRepository;
import co.com.banking.loan.model.loan.Loan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * ADAPTER (Driven) — Implementa el puerto LoanRepository
 *
 * Adapta la interfaz del dominio a R2DBC (driver reactivo para PostgreSQL).
 * El dominio solo conoce LoanRepository (port), nunca este adapter.
 *
 * Patrón ADAPTER (GoF Estructural):
 *   Target    = LoanRepository (puerto del dominio)
 *   Adaptee   = R2dbcLoanJpaRepository (Spring Data R2DBC)
 *   Adapter   = esta clase
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class LoanRepositoryAdapter implements LoanRepository {

    private final R2dbcLoanJpaRepository jpaRepository;
    private final LoanEntityMapper mapper;

    @Override
    public Mono<Loan> save(Loan loan) {
        return jpaRepository.save(mapper.toEntity(loan))
                .map(mapper::toDomain)
                .doOnSuccess(saved -> log.debug("Préstamo persistido: id={}", saved.getId()));
    }

    @Override
    public Mono<Loan> findById(String id) {
        return jpaRepository.findById(id)
                .map(mapper::toDomain);
    }

    @Override
    public Flux<Loan> findByCustomerId(String customerId) {
        return jpaRepository.findByCustomerId(customerId)
                .map(mapper::toDomain);
    }

    @Override
    public Mono<Loan> update(Loan loan) {
        return jpaRepository.save(mapper.toEntity(loan))
                .map(mapper::toDomain);
    }

    @Override
    public Mono<Boolean> existsByCustomerIdAndStatusIn(String customerId, List<String> statuses) {
        return jpaRepository.existsByCustomerIdAndStatusIn(customerId, statuses);
    }
}
