package co.com.banking.account.web.shared.application;

import co.com.banking.account.model.shared.exception.ecs.BusinessExceptionECS;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * MANEJADOR GLOBAL DE EXCEPCIONES.
 * Manifiesto: ubicado en entry-points/reactive-web/shared/application.
 * Gestiona: BusinessException y excepciones no conocidas.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Excepciones de negocio controladas */
    @ExceptionHandler(BusinessExceptionECS.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleBusinessException(BusinessExceptionECS ex) {
        log.warn("[{}] Excepción de negocio: code={}, msg={}",
                ex.getLogCode(), ex.getErrorCode(), ex.getMessage());
        return Mono.just(ResponseEntity
                .status(ex.getStatus())
                .body(Map.of(
                        "timestamp", LocalDateTime.now().toString(),
                        "errorCode", ex.getErrorCode(),
                        "message", ex.getMessage(),
                        "logCode", ex.getLogCode()
                )));
    }

    /** Excepciones no controladas */
    @ExceptionHandler(Exception.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleUnknownException(Exception ex) {
        log.error("Excepción no controlada: {}", ex.getMessage(), ex);
        return Mono.just(ResponseEntity
                .internalServerError()
                .body(Map.of(
                        "timestamp", LocalDateTime.now().toString(),
                        "errorCode", "SYS-500",
                        "message", "Error interno del servidor"
                )));
    }
}
