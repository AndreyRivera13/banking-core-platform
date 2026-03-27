package co.com.banking.loan.usecase;

import co.com.banking.loan.model.gateways.CreditPolicy;
import co.com.banking.loan.model.gateways.LoanEventPublisher;
import co.com.banking.loan.model.gateways.LoanRepository;
import co.com.banking.loan.model.loan.Loan;
import co.com.banking.loan.model.loan.LoanStatus;
import co.com.banking.loan.model.vo.CreditScore;
import co.com.banking.loan.model.vo.LoanAmount;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;

/**
 * USE CASE — Solicitud y gestión de préstamos bancarios
 *
 * Orquesta el flujo de negocio usando:
 *   - STRATEGY Pattern   : CreditPolicy (política inyectada por DI)
 *   - OBSERVER Pattern   : LoanEventPublisher (Kafka)
 *   - FACADE Pattern     : oculta la complejidad de BD + caché + eventos
 *
 * Programación REACTIVA (Manifiesto Reactivo):
 *   - Responsive  : responde sin bloquear threads
 *   - Resilient   : onErrorResume para fallbacks
 *   - Elastic     : Schedulers.boundedElastic() para I/O
 *   - Message-driven: eventos publicados a Kafka
 */
@Slf4j
@RequiredArgsConstructor
public class RequestLoanUseCase {

    private final LoanRepository loanRepository;
    private final CreditPolicy creditPolicy;           // STRATEGY
    private final LoanEventPublisher eventPublisher;   // OBSERVER

    /**
     * Solicitar un nuevo préstamo.
     *
     * Flujo:
     *   1. Validar que el cliente no tenga préstamos activos
     *   2. Crear el Aggregate Root con estado PENDING
     *   3. Persistir en BD
     *   4. Publicar evento loan.requested a Kafka
     */
    public Mono<Loan> requestLoan(String customerId, LoanAmount amount,
                                   CreditScore creditScore, Integer termMonths) {

        log.info("Iniciando solicitud de préstamo: customer={}, amount={}", customerId, amount);

        return validateNoPendingLoans(customerId)
                .then(Mono.just(Loan.create(customerId, amount, creditScore, termMonths)))
                .flatMap(loanRepository::save)
                .flatMap(saved ->
                    eventPublisher.publishLoanRequested(saved)
                            .thenReturn(saved)
                )
                .doOnSuccess(loan -> log.info("Préstamo creado: id={}, status={}", loan.getId(), loan.getStatus()))
                .doOnError(e -> log.error("Error creando préstamo para customer={}: {}", customerId, e.getMessage()))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Evaluar y aprobar/rechazar un préstamo usando la CreditPolicy (Strategy).
     *
     * El dominio delega en la política inyectada — sin conocer cuál es.
     */
    public Mono<Loan> evaluateLoan(String loanId) {
        return loanRepository.findById(loanId)
                .switchIfEmpty(Mono.error(new LoanNotFoundException(loanId)))
                .filter(Loan::isPending)
                .switchIfEmpty(Mono.error(new IllegalStateException("El préstamo no está en estado PENDING")))
                .flatMap(loan ->
                    creditPolicy.evaluate(loan)                   // STRATEGY: delega evaluación
                            .map(loan::approve)                   // Aprueba con la tasa calculada
                            .onErrorResume(e ->
                                Mono.just(loan.reject(e.getMessage())))  // Rechaza con el motivo
                )
                .flatMap(loanRepository::update)
                .flatMap(updated -> publishStatusEvent(updated).thenReturn(updated))
                .doOnSuccess(l -> log.info("Préstamo evaluado: id={}, status={}", l.getId(), l.getStatus()))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Desembolsar un préstamo aprobado.
     */
    public Mono<Loan> disburseLoan(String loanId) {
        return loanRepository.findById(loanId)
                .switchIfEmpty(Mono.error(new LoanNotFoundException(loanId)))
                .map(Loan::disburse)
                .flatMap(loanRepository::update)
                .flatMap(disbursed ->
                    eventPublisher.publishLoanDisbursed(disbursed)
                            .thenReturn(disbursed)
                )
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Consultar todos los préstamos de un cliente.
     * Flux<T> — 0 a N elementos asíncronos.
     */
    public Flux<Loan> getLoansByCustomer(String customerId) {
        return loanRepository.findByCustomerId(customerId)
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Consultar un préstamo por ID.
     * Mono<T> — 0 o 1 elemento asíncrono.
     */
    public Mono<Loan> getLoanById(String loanId) {
        return loanRepository.findById(loanId)
                .switchIfEmpty(Mono.error(new LoanNotFoundException(loanId)));
    }

    // ─── Helpers privados ────────────────────────────────────────────────────

    private Mono<Void> validateNoPendingLoans(String customerId) {
        return loanRepository
                .existsByCustomerIdAndStatusIn(customerId,
                        List.of(LoanStatus.PENDING.name(), LoanStatus.APPROVED.name()))
                .flatMap(exists -> exists
                        ? Mono.error(new IllegalStateException(
                                "El cliente ya tiene un préstamo activo o pendiente"))
                        : Mono.empty()
                );
    }

    private Mono<Void> publishStatusEvent(Loan loan) {
        return switch (loan.getStatus()) {
            case APPROVED  -> eventPublisher.publishLoanApproved(loan);
            case REJECTED  -> eventPublisher.publishLoanRejected(loan);
            case DISBURSED -> eventPublisher.publishLoanDisbursed(loan);
            default        -> Mono.empty();
        };
    }
}
