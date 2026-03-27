package co.com.banking.account.model.shared.exception.ecs;

import org.springframework.http.HttpStatus;

/**
 * Interfaz de gestión de errores — manifiesto: implementada por ConstantBusinessException.
 */
public interface ErrorManagement {
    HttpStatus getStatus();
    String getMessage();
    String getErrorCode();
    String getInternalMessage();
    String getLogCode();
}
