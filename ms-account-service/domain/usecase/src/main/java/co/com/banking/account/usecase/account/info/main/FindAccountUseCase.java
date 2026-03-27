package co.com.banking.account.usecase.account.info.main;

import co.com.banking.account.model.account.main.gateway.AccountReadGateway;
import co.com.banking.account.model.account.main.model.Account;
import co.com.banking.account.model.shared.cqrs.ContextData;
import co.com.banking.account.model.shared.cqrs.Query;
import co.com.banking.account.model.shared.exception.ecs.BusinessException;
import co.com.banking.account.model.shared.exception.ecs.ConstantBusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * CASO DE USO — Consultar cuenta bancaria (info).
 * Manifiesto: retorna Payload + ContextData.
 */
@Slf4j
@RequiredArgsConstructor
public class FindAccountUseCase {

    private final AccountReadGateway accountReadGateway;

    /** Buscar por ID — retorna el account con el contexto */
    public Mono<AccountResult> execute(Query<String> query) {
        ContextData ctx = query.getContext();
        return accountReadGateway.findById(query.getPayload())
                .switchIfEmpty(Mono.error(new BusinessException(
                        ConstantBusinessException.ACCOUNT_NOT_FOUND)))
                .map(account -> new AccountResult(account, ctx))
                .doOnSuccess(r -> log.debug("[{}] Cuenta encontrada: id={}",
                        ctx.getMessageId(), r.account().getId()))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /** Buscar por número de cuenta */
    public Mono<AccountResult> executeByNumber(Query<String> query) {
        ContextData ctx = query.getContext();
        return accountReadGateway.findByAccountNumber(query.getPayload())
                .switchIfEmpty(Mono.error(new BusinessException(
                        ConstantBusinessException.ACCOUNT_NOT_FOUND)))
                .map(account -> new AccountResult(account, ctx))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /** Listar todas las cuentas de un propietario */
    public Flux<AccountResult> executeByOwner(Query<String> query) {
        ContextData ctx = query.getContext();
        return accountReadGateway.findByOwnerId(query.getPayload())
                .map(account -> new AccountResult(account, ctx))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /** Resultado: payload + contexto de trazabilidad */
    public record AccountResult(Account account, ContextData context) {}
}
