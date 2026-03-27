package co.com.banking.transaction.web;

import co.com.banking.transaction.model.shared.cqrs.ContextData;
import co.com.banking.transaction.model.transaction.Transaction;
import co.com.banking.transaction.usecase.ExecuteTransferUseCase;
import co.com.banking.transaction.model.gateways.TransactionRepository;
import co.com.banking.transaction.model.shared.exception.ecs.BusinessExceptionECS;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * CONTROLLER — Transacciones bancarias (REST entry-point).
 * Expone tanto operaciones de escritura (management) como lectura (info).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final ExecuteTransferUseCase executeTransferUseCase;
    private final TransactionRepository transactionRepository;

    /** POST /api/v1/transactions/transfer */
    @PostMapping("/transfer")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<ResponseEntity<TransactionResponse>> transfer(
            @RequestBody TransferRequest request,
            @RequestHeader(value = "message-id", required = false) String messageId,
            @RequestHeader(value = "x-request-id", required = false) String xRequestId) {

        String mid = ifBlank(messageId, UUID.randomUUID().toString());
        String xrid = ifBlank(xRequestId, mid);

        return executeTransferUseCase.transfer(
                request.sourceAccountId(),
                request.targetAccountId(),
                request.amount(),
                request.description())
                .map(tx -> ResponseEntity.status(HttpStatus.CREATED)
                        .header("x-request-id", xrid)
                        .body(TransactionResponse.from(tx)));
    }

    /** GET /api/v1/transactions/{id} */
    @GetMapping("/{id}")
    public Mono<ResponseEntity<TransactionResponse>> findById(
            @PathVariable String id,
            @RequestHeader(value = "message-id", required = false) String messageId,
            @RequestHeader(value = "x-request-id", required = false) String xRequestId) {

        String mid = ifBlank(messageId, UUID.randomUUID().toString());
        return transactionRepository.findById(id)
                .map(tx -> ResponseEntity.ok()
                        .header("x-request-id", ifBlank(xRequestId, mid))
                        .body(TransactionResponse.from(tx)))
                .switchIfEmpty(Mono.just(ResponseEntity.notFound().<TransactionResponse>build()));
    }

    /** GET /api/v1/transactions?sourceAccountId={id} */
    @GetMapping
    public Flux<TransactionResponse> findByAccount(
            @RequestParam String sourceAccountId) {
        return transactionRepository.findBySourceAccountId(sourceAccountId)
                .map(TransactionResponse::from);
    }

    @ExceptionHandler(BusinessExceptionECS.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleBusiness(BusinessExceptionECS ex) {
        return Mono.just(ResponseEntity.status(ex.getStatus())
                .body(Map.of("errorCode", ex.getErrorCode(), "message", ex.getMessage(),
                        "timestamp", LocalDateTime.now().toString())));
    }

    @ExceptionHandler(Exception.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleUnknown(Exception ex) {
        log.error("Error inesperado: {}", ex.getMessage(), ex);
        return Mono.just(ResponseEntity.internalServerError()
                .body(Map.of("errorCode", "SYS-500", "message", "Error interno del servidor")));
    }

    private String ifBlank(String v, String fallback) {
        return (v != null && !v.isBlank()) ? v : fallback;
    }

    public record TransferRequest(String sourceAccountId, String targetAccountId,
                                   BigDecimal amount, String description) {}

    @Getter @Builder
    public static class TransactionResponse {
        private final String id;
        private final String sourceAccountId;
        private final String targetAccountId;
        private final BigDecimal amount;
        private final String status;
        private final LocalDateTime createdAt;

        public static TransactionResponse from(Transaction tx) {
            return TransactionResponse.builder()
                    .id(tx.getId())
                    .sourceAccountId(tx.getSourceAccountId())
                    .targetAccountId(tx.getTargetAccountId())
                    .amount(tx.getAmount())
                    .status(tx.getStatus().name())
                    .createdAt(tx.getCreatedAt())
                    .build();
        }
    }
}
