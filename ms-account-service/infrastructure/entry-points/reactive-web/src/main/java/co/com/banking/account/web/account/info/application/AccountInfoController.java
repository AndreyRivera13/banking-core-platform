package co.com.banking.account.web.account.info.application;

import co.com.banking.account.model.shared.cqrs.ContextData;
import co.com.banking.account.model.shared.cqrs.Query;
import co.com.banking.account.usecase.account.info.main.FindAccountUseCase;
import co.com.banking.account.web.account.info.domain.AccountResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.UUID;

/**
 * CONTROLLER — Operaciones de lectura sobre cuentas (info).
 * Manifiesto: entry-points/reactive-web/{aggregate}/info/application.
 * Header x-request-id obligatorio en response.
 */
@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class AccountInfoController {

    private final FindAccountUseCase findAccountUseCase;

    /** GET /api/v1/accounts/{id} */
    @GetMapping("/{accountId}")
    public Mono<ResponseEntity<AccountResponse>> findById(
            @PathVariable String accountId,
            @RequestHeader(value = "message-id", required = false) String messageId,
            @RequestHeader(value = "x-request-id", required = false) String xRequestId) {

        ContextData ctx = ContextData.of(
                ifBlank(messageId, UUID.randomUUID().toString()), xRequestId);

        return findAccountUseCase.execute(Query.of(accountId, ctx))
                .map(result -> ResponseEntity.ok()
                        .header("x-request-id", result.context().getXRequestId())
                        .body(AccountResponse.from(result.account())));
    }

    /** GET /api/v1/accounts?ownerId={ownerId} */
    @GetMapping
    public Flux<AccountResponse> findByOwner(
            @RequestParam String ownerId,
            @RequestHeader(value = "message-id", required = false) String messageId,
            @RequestHeader(value = "x-request-id", required = false) String xRequestId) {

        ContextData ctx = ContextData.of(
                ifBlank(messageId, UUID.randomUUID().toString()), xRequestId);

        return findAccountUseCase.executeByOwner(Query.of(ownerId, ctx))
                .map(result -> AccountResponse.from(result.account()));
    }

    private String ifBlank(String value, String fallback) {
        return (value != null && !value.isBlank()) ? value : fallback;
    }
}
