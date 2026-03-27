package co.com.banking.loan.usecase;

import co.com.banking.loan.model.vo.InterestRate;
import co.com.banking.loan.model.vo.LoanAmount;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

/**
 * USE CASE — Cálculo de cuotas e intereses
 *
 * Demuestra:
 *   - Concurrencia con ExecutorService, Callable y Future
 *   - CompletableFuture para composición asíncrona
 *   - Virtual Threads (Java 21)
 *   - Integración reactiva con Mono.fromCallable()
 */
@Slf4j
public class CalculateInstallmentsUseCase {

    /**
     * Calcula el plan de amortización de forma reactiva.
     * Mono.fromCallable() integra código bloqueante en el modelo reactivo.
     */
    public Mono<LoanAmortizationPlan> calculatePlan(LoanAmount principal,
                                                     InterestRate rate,
                                                     int termMonths) {
        return Mono.fromCallable(() -> buildAmortizationPlan(principal, rate, termMonths))
                .subscribeOn(Schedulers.boundedElastic()); // I/O pool — no bloquea el event loop
    }

    /**
     * CONCURRENCIA — Compara múltiples escenarios de préstamo en paralelo.
     *
     * Demuestra:
     *   - ExecutorService con pool de threads (availableProcessors)
     *   - Callable<T>: tarea con valor de retorno (vs Runnable sin retorno)
     *   - Future<T>: handle para obtener el resultado asíncrono
     *   - CompletableFuture: composición moderna de tareas asíncronas
     */
    public Mono<List<LoanScenario>> compareScenarios(LoanAmount principal,
                                                      List<Integer> termOptions) {
        return Mono.fromCallable(() -> {

            // ExecutorService con Virtual Threads de Java 21
            // Más ligeros que platform threads, ideal para I/O
            ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

            try {
                // Callable<T>: tarea CON retorno (a diferencia de Runnable)
                List<Callable<LoanScenario>> tasks = termOptions.stream()
                        .map(term -> (Callable<LoanScenario>) () -> {
                            InterestRate rate = getBaseRate(term);
                            BigDecimal installment = rate.calculateMonthlyInstallment(principal, term);
                            log.debug("Escenario calculado: term={}, cuota={} [thread={}]",
                                    term, installment, Thread.currentThread().getName());
                            return new LoanScenario(term, rate, installment);
                        })
                        .toList();

                // invokeAll espera que TODOS los Callable terminen
                List<Future<LoanScenario>> futures = executor.invokeAll(tasks);

                // Recolectar resultados de los Future<T>
                List<LoanScenario> scenarios = new ArrayList<>();
                for (Future<LoanScenario> future : futures) {
                    scenarios.add(future.get(5, TimeUnit.SECONDS));
                }
                return scenarios;

            } finally {
                executor.shutdown(); // Liberar resources del pool
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * COMPLETABLE FUTURE — composición asíncrona moderna.
     * Alternativa a Future para cadenas de transformación.
     */
    public CompletableFuture<BigDecimal> calculateTotalInterestAsync(LoanAmount principal,
                                                                      InterestRate rate,
                                                                      int termMonths) {
        return CompletableFuture
                .supplyAsync(() -> rate.calculateMonthlyInstallment(principal, termMonths))
                .thenApply(monthlyInstallment ->
                        monthlyInstallment.multiply(BigDecimal.valueOf(termMonths))
                                         .subtract(principal.getValue())
                )
                .exceptionally(e -> {
                    log.error("Error calculando interés total: {}", e.getMessage());
                    return BigDecimal.ZERO;
                });
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private LoanAmortizationPlan buildAmortizationPlan(LoanAmount principal,
                                                        InterestRate rate,
                                                        int termMonths) {
        BigDecimal monthlyInstallment = rate.calculateMonthlyInstallment(principal, termMonths);
        BigDecimal totalPayment = monthlyInstallment.multiply(BigDecimal.valueOf(termMonths));
        BigDecimal totalInterest = totalPayment.subtract(principal.getValue());

        return new LoanAmortizationPlan(principal, rate, termMonths, monthlyInstallment,
                totalPayment, totalInterest);
    }

    private InterestRate getBaseRate(int termMonths) {
        // Política simple: a mayor plazo, mayor tasa
        if (termMonths <= 12)  return InterestRate.of(BigDecimal.valueOf(1.2));
        if (termMonths <= 36)  return InterestRate.of(BigDecimal.valueOf(1.5));
        if (termMonths <= 60)  return InterestRate.of(BigDecimal.valueOf(1.8));
        return InterestRate.of(BigDecimal.valueOf(2.0));
    }

    // ─── Inner records ───────────────────────────────────────────────────────

    public record LoanScenario(int termMonths, InterestRate rate, BigDecimal monthlyInstallment) {}

    public record LoanAmortizationPlan(
            LoanAmount principal,
            InterestRate rate,
            int termMonths,
            BigDecimal monthlyInstallment,
            BigDecimal totalPayment,
            BigDecimal totalInterest
    ) {}
}
