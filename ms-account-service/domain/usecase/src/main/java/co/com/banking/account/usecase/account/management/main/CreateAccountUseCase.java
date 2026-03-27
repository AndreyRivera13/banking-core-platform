package co.com.banking.account.usecase.account.management.main;

import co.com.banking.account.model.account.main.gateway.AccountReadGateway;
import co.com.banking.account.model.account.main.gateway.AccountWriteGateway;
import co.com.banking.account.model.account.main.model.Account;
import co.com.banking.account.model.account.main.value.AccountNumber;
import co.com.banking.account.model.shared.exception.ecs.BusinessException;
import co.com.banking.account.model.shared.exception.ecs.ConstantBusinessException;
import co.com.banking.account.model.shared.cqrs.Command;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * CASO DE USO — Creación de cuenta bancaria (management).
 * Manifiesto: único método execute(Command&lt;CreateAccountData&gt;).
 */
@Slf4j
@RequiredArgsConstructor
public class CreateAccountUseCase {

    private final AccountReadGateway accountReadGateway;
    private final AccountWriteGateway accountWriteGateway;

    /**
     * Abre una nueva cuenta bancaria.
     * Flujo: validar unicidad de número → crear aggregate → persistir.
     */
    public Mono<Void> execute(Command<CreateAccountData> command) {
        CreateAccountData data = command.getPayload();
        String messageId = command.getContext().getMessageId();

        return accountReadGateway.existsByAccountNumber(data.accountNumber())
                .filter(exists -> !exists)
                .switchIfEmpty(Mono.error(new BusinessException(
                        ConstantBusinessException.ACCOUNT_NUMBER_ALREADY_EXISTS)))
                .then(Mono.just(Account.open(
                        data.ownerId(),
                        new AccountNumber(data.accountNumber()),
                        Account.AccountType.valueOf(data.accountType())
                )))
                .flatMap(accountWriteGateway::save)
                .doOnSuccess(a -> log.info("[{}] Cuenta creada: id={}, owner={}",
                        messageId, a.getId(), a.getOwnerId()))
                .then()
                .subscribeOn(Schedulers.boundedElastic());
    }

    /** DTO de carga útil para Command — solo la info necesaria */
    public record CreateAccountData(String ownerId, String accountNumber, String accountType) {}
}
