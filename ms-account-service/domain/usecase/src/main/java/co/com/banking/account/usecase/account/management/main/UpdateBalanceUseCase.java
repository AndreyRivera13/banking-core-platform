package co.com.banking.account.usecase.account.management.main;

import co.com.banking.account.model.account.main.gateway.AccountReadGateway;
import co.com.banking.account.model.account.main.gateway.AccountWriteGateway;
import co.com.banking.account.model.account.main.model.Account;
import co.com.banking.account.model.shared.exception.ecs.BusinessException;
import co.com.banking.account.model.shared.exception.ecs.ConstantBusinessException;
import co.com.banking.account.model.shared.cqrs.Command;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.math.BigDecimal;

/**
 * CASO DE USO — Actualizar saldo de cuenta (management).
 * Manifiesto: único método execute(Command).
 */
@Slf4j
@RequiredArgsConstructor
public class UpdateBalanceUseCase {

    private final AccountReadGateway accountReadGateway;
    private final AccountWriteGateway accountWriteGateway;

    public Mono<Void> execute(Command<UpdateBalanceData> command) {
        UpdateBalanceData data = command.getPayload();
        String messageId = command.getContext().getMessageId();

        return accountReadGateway.findById(data.accountId())
                .switchIfEmpty(Mono.error(new BusinessException(
                        ConstantBusinessException.ACCOUNT_NOT_FOUND)))
                .map(account -> applyOperation(account, data))
                .flatMap(accountWriteGateway::update)
                .doOnSuccess(a -> log.info("[{}] Saldo actualizado: accountId={}, op={}",
                        messageId, a.getId(), data.operation()))
                .then()
                .subscribeOn(Schedulers.boundedElastic());
    }

    private Account applyOperation(Account account, UpdateBalanceData data) {
        return switch (data.operation()) {
            case DEPOSIT  -> account.deposit(data.amount());
            case WITHDRAW -> account.withdraw(data.amount());
        };
    }

    public record UpdateBalanceData(String accountId, BigDecimal amount, Operation operation) {}
    public enum Operation { DEPOSIT, WITHDRAW }
}
