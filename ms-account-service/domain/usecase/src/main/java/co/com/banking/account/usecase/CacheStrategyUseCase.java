package co.com.banking.account.usecase;

import co.com.banking.account.model.account.Account;
import co.com.banking.account.model.gateways.AccountRepository;
import co.com.banking.account.model.gateways.AccountCacheGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;

/**
 * USE CASE — Estrategias de caché con Redis
 *
 * Las 4 estrategias principales y cuándo usar cada una:
 *
 * ┌─────────────────────────────────────────────────────────────────────┐
 * │ CACHE-ASIDE (Lazy Loading)                                          │
 * │  Lee: busca en caché → si miss → lee BD → guarda en caché          │
 * │  Escribe: escribe SOLO en BD (caché se llena cuando se consulte)    │
 * │  Cuándo: lecturas frecuentes, datos que no siempre se necesitan     │
 * │  En el banco: saldo de cuentas poco consultadas                     │
 * ├─────────────────────────────────────────────────────────────────────┤
 * │ READ-THROUGH                                                        │
 * │  La CACHÉ es quien lee la BD cuando hay miss (no el app)            │
 * │  La app siempre habla con la caché, nunca con la BD directamente    │
 * │  Cuándo: simplicidad en el código de la app                        │
 * │  En el banco: perfil del cliente (datos que raramente cambian)      │
 * ├─────────────────────────────────────────────────────────────────────┤
 * │ WRITE-THROUGH                                                       │
 * │  Escribe SIEMPRE en caché Y BD de forma síncrona                   │
 * │  Garantiza consistencia — nunca hay datos en BD sin estar en caché  │
 * │  Cuándo: consistencia crítica, datos muy leídos                    │
 * │  En el banco: saldo de cuentas premium con alto volumen de consultas│
 * ├─────────────────────────────────────────────────────────────────────┤
 * │ WRITE-BEHIND (Write-Back)                                           │
 * │  Escribe en caché → responde al cliente → persiste en BD ASYNC     │
 * │  Máxima performance, riesgo de pérdida si cae antes de persistir   │
 * │  Cuándo: alto volumen de escrituras, tolerancia a pequeñas pérdidas │
 * │  En el banco: contadores de intentos fallidos de login             │
 * └─────────────────────────────────────────────────────────────────────┘
 */
@Slf4j
@RequiredArgsConstructor
public class CacheStrategyUseCase {

    private final AccountRepository dbRepository;
    private final AccountCacheGateway cacheGateway;

    private static final Duration CACHE_TTL = Duration.ofMinutes(30);

    // ─── 1. CACHE-ASIDE (Lazy Loading) ───────────────────────────────────────
    /**
     * Estrategia de la célula actual en Bancolombia para consulta de saldos.
     *
     * Flujo:
     *   1. Buscar en Redis
     *   2. HIT  → retornar del caché (rápido, ~1ms)
     *   3. MISS → buscar en PostgreSQL → guardar en Redis → retornar
     */
    public Mono<Account> findByIdCacheAside(String accountId) {
        return cacheGateway.findById(accountId)
                .doOnNext(a -> log.debug("Cache HIT: accountId={}", accountId))
                .switchIfEmpty(
                    dbRepository.findById(accountId)
                            .doOnNext(a -> log.debug("Cache MISS → BD: accountId={}", accountId))
                            .flatMap(account ->
                                cacheGateway.save(account, CACHE_TTL)
                                        .thenReturn(account)
                            )
                )
                .switchIfEmpty(Mono.error(new AccountNotFoundException(accountId)))
                .subscribeOn(Schedulers.boundedElastic());
    }

    // ─── 2. WRITE-THROUGH ────────────────────────────────────────────────────
    /**
     * Actualización de saldo con Write-Through.
     * Garantiza que Redis y PostgreSQL siempre están sincronizados.
     *
     * Flujo:
     *   1. Guardar en PostgreSQL
     *   2. Guardar en Redis (misma transacción lógica)
     *   3. Retornar al cliente
     *
     * Usado en: cuentas premium que tienen >100 consultas/segundo de saldo.
     */
    public Mono<Account> updateBalanceWriteThrough(Account account) {
        return dbRepository.save(account)
                .flatMap(saved ->
                    cacheGateway.save(saved, CACHE_TTL)
                            .thenReturn(saved)
                )
                .doOnSuccess(a -> log.debug("Write-Through OK: accountId={}, balance={}",
                        a.getId(), a.getBalance()))
                .subscribeOn(Schedulers.boundedElastic());
    }

    // ─── 3. READ-THROUGH ─────────────────────────────────────────────────────
    /**
     * La caché actúa como intermediario transparente.
     * El cliente solo habla con Redis — si hay miss, Redis llama a la BD.
     *
     * Implementado aquí en la app (Redis nativo requiere módulo especial).
     * Diferencia con Cache-Aside: el método de carga está encapsulado
     * EN el gateway de caché, no en el use case.
     *
     * Usado en: perfil del cliente (nombre, dirección, límites).
     */
    public Mono<Account> findByIdReadThrough(String accountId) {
        // El gateway encapsula la lógica de carga desde BD
        return cacheGateway.findOrLoad(accountId,
                () -> dbRepository.findById(accountId),
                CACHE_TTL)
                .subscribeOn(Schedulers.boundedElastic());
    }

    // ─── 4. WRITE-BEHIND (Write-Back) ────────────────────────────────────────
    /**
     * Escritura asíncrona: responde inmediatamente, persiste en BD después.
     * Riesgo: si Redis cae antes del flush, se pierde la escritura.
     *
     * Usado en: contadores de intentos de login fallidos (eventual consistency OK).
     * NO usar en: saldos bancarios (requieren durabilidad inmediata).
     */
    public Mono<Void> incrementFailedAttemptWriteBehind(String accountId) {
        return cacheGateway.incrementCounter("failed_attempts:" + accountId)
                .doOnSuccess(count -> {
                    log.debug("Write-Behind: incrementado contador para accountId={}, count={}",
                            accountId, count);
                    // La persistencia en BD ocurre de forma asíncrona
                    // (via un scheduler job o cuando el contador se vacía de Redis)
                    if (count >= 3) {
                        persistFailedAttemptsAsync(accountId, count);
                    }
                })
                .then();
    }

    private void persistFailedAttemptsAsync(String accountId, long count) {
        // Persistir en BD sin bloquear el hilo actual
        dbRepository.updateFailedAttempts(accountId, (int) count)
                .subscribeOn(Schedulers.boundedElastic())
                .subscribe(
                    v  -> log.info("Write-Behind flush OK: accountId={}", accountId),
                    e  -> log.error("Write-Behind flush FAILED: accountId={}: {}", accountId, e.getMessage())
                );
    }
}
