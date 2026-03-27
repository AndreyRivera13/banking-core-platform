package co.com.banking.account.web.account.management.application;

import co.com.banking.account.model.shared.cqrs.Command;
import co.com.banking.account.model.shared.cqrs.ContextData;
import co.com.banking.account.usecase.account.management.main.CreateAccountUseCase;
import co.com.banking.account.usecase.account.management.main.UpdateBalanceUseCase;
import co.com.banking.account.web.account.management.domain.BalanceOperationRequest;
import co.com.banking.account.web.account.management.domain.CreateAccountRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * CONTROLLER — Operaciones de escritura sobre cuentas (management).
 * Manifiesto: entry-points/reactive-web/{aggregate}/management/application.
 * Headers obligatorios: x-request-id en response (manifiesto).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class AccountManagementController {

    private final CreateAccountUseCase createAccountUseCase;
    private final UpdateBalanceUseCase updateBalanceUseCase;

    /**
     * POST /api/v1/accounts — Abrir nueva cuenta bancaria.
     * Cabeceras obligatorias: message-id (trazabilidad).
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<ResponseEntity<Void>> createAccount(
            @RequestBody CreateAccountRequest request,
            @RequestHeader(value = "message-id", required = false) String messageId,
            @RequestHeader(value = "x-request-id", required = false) String xRequestId) {

        String resolvedMessageId = maybeGenerate(messageId);
        ContextData context = ContextData.of(resolvedMessageId, xRequestId);

        Command<CreateAccountUseCase.CreateAccountData> command = Command.of(
                new CreateAccountUseCase.CreateAccountData(
                        request.getOwnerId(),
                        request.getAccountNumber(),
                        request.getAccountType()),
                context);

        return createAccountUseCase.execute(command)
                .then(Mono.just(ResponseEntity.status(HttpStatus.CREATED)
                        .<Void>build()
                        .mutate().header("x-request-id",
                                context.getXRequestId()).build()));
    }

    /**
     * POST /api/v1/accounts/{id}/operations — Depositar o retirar fondos.
     */
    @PostMapping("/{accountId}/operations")
    public Mono<ResponseEntity<Void>> balanceOperation(
            @PathVariable String accountId,
            @RequestBody BalanceOperationRequest request,
            @RequestHeader(value = "message-id", required = false) String messageId,
            @RequestHeader(value = "x-request-id", required = false) String xRequestId) {

        String resolvedMessageId = maybeGenerate(messageId);
        ContextData context = ContextData.of(resolvedMessageId, xRequestId);

        Command<UpdateBalanceUseCase.UpdateBalanceData> command = Command.of(
                new UpdateBalanceUseCase.UpdateBalanceData(
                        accountId,
                        request.getAmount(),
                        UpdateBalanceUseCase.Operation.valueOf(request.getOperation())),
                context);

        return updateBalanceUseCase.execute(command)
                .then(Mono.just(ResponseEntity.ok()
                        .<Void>build()
                        .mutate().header("x-request-id",
                                context.getXRequestId()).build()));
    }

    private String maybeGenerate(String value) {
        return (value != null && !value.isBlank()) ? value : UUID.randomUUID().toString();
    }
}
