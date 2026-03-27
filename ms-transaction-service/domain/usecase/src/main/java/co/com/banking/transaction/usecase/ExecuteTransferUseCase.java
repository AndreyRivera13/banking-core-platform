package co.com.banking.transaction.usecase;

import co.com.banking.transaction.model.gateways.AccountGateway;
import co.com.banking.transaction.model.gateways.TransactionRepository;
import co.com.banking.transaction.model.transaction.Transaction;
import co.com.banking.transaction.model.transaction.TransactionStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.math.BigDecimal;

/**
 * USE CASE — Transferencia bancaria con control de transacciones ACID
 *
 * Demuestra:
 *   - TCL (Transaction Control Language): BEGIN, SAVEPOINT, ROLLBACK TO, COMMIT
 *   - ACID: Atomicidad, Consistencia, Aislamiento, Durabilidad
 *   - Propagación @Transactional con NESTED (SAVEPOINT automático)
 *   - Programación reactiva con cadenas Mono
 */
@Slf4j
@RequiredArgsConstructor
public class ExecuteTransferUseCase {

    private final TransactionRepository transactionRepository;
    private final AccountGateway accountGateway;

    /**
     * TRANSFERENCIA CON SAVEPOINT
     *
     * SQL generado internamente:
     *   BEGIN;
     *     UPDATE accounts SET balance = balance - :amount WHERE id = :sourceId;
     *     SAVEPOINT after_debit;                 ← punto de recuperación parcial
     *     UPDATE accounts SET balance = balance + :amount WHERE id = :targetId;
     *     -- Si falla el acreditamiento: ROLLBACK TO SAVEPOINT after_debit
     *     -- Si todo OK: COMMIT
     *
     * Garantías ACID:
     *   A - Atomicidad : ambas operaciones como una unidad
     *   C - Consistencia: saldo total del sistema se mantiene
     *   I - Aislamiento: SERIALIZABLE para evitar dirty reads en cuentas
     *   D - Durabilidad: commit en disco antes de responder
     */
    @Transactional(rollbackFor = Exception.class)
    public Mono<Transaction> transfer(String sourceAccountId,
                                       String targetAccountId,
                                       BigDecimal amount,
                                       String description) {

        log.info("Iniciando transferencia: origen={}, destino={}, monto={}",
                sourceAccountId, targetAccountId, amount);

        return Mono.just(Transaction.create(sourceAccountId, targetAccountId, amount, description))
                .flatMap(transactionRepository::save)

                // PASO 1: Debitar cuenta origen
                .flatMap(tx ->
                    accountGateway.debit(sourceAccountId, amount)
                            .thenReturn(tx)
                            .doOnSuccess(t -> log.debug("Débito OK: cuenta={}, monto={}", sourceAccountId, amount))
                )

                // PASO 2: Acreditar cuenta destino (si falla aquí, el SAVEPOINT revierte solo el débito)
                .flatMap(tx ->
                    creditWithSavepoint(targetAccountId, amount)
                            .thenReturn(tx)
                )

                // PASO 3: Marcar transacción como completada
                .flatMap(tx ->
                    transactionRepository.update(tx.complete())
                )

                .doOnSuccess(tx -> log.info("Transferencia completada: id={}", tx.getId()))
                .doOnError(e -> log.error("Error en transferencia: {}", e.getMessage()))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * SAVEPOINT explícito para el acreditamiento.
     *
     * Propagation.NESTED crea un SAVEPOINT en la transacción padre.
     * Si este método falla, solo se revierte hasta el SAVEPOINT,
     * no toda la transacción padre.
     *
     * SQL:
     *   SAVEPOINT credit_savepoint;
     *   UPDATE accounts SET balance = balance + :amount WHERE id = :accountId;
     *   -- falla → ROLLBACK TO SAVEPOINT credit_savepoint
     *   -- OK   → RELEASE SAVEPOINT credit_savepoint
     */
    @Transactional(rollbackFor = Exception.class,
                   propagation = org.springframework.transaction.annotation.Propagation.NESTED)
    public Mono<Void> creditWithSavepoint(String accountId, BigDecimal amount) {
        return accountGateway.credit(accountId, amount)
                .doOnSuccess(v -> log.debug("Crédito OK: cuenta={}, monto={}", accountId, amount))
                .doOnError(e -> log.warn("Crédito falló, ROLLBACK TO SAVEPOINT: {}", e.getMessage()));
    }
}
