package co.com.banking.account.model.shared.exception.ecs;

import org.springframework.http.HttpStatus;

/**
 * Registro centralizado de todas las excepciones del sistema.
 * Manifiesto: Enum que implementa ErrorManagement.
 * Campos: status, message, errorCode, internalMessage, logCode.
 */
public enum ConstantBusinessException implements ErrorManagement {

    ACCOUNT_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "La cuenta bancaria no fue encontrada",
            "ACC-001",
            "No se encontró la cuenta con el ID proporcionado en la base de datos",
            "ACC-LOG-001"
    ),
    ACCOUNT_INACTIVE(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "La cuenta bancaria no está activa",
            "ACC-002",
            "La cuenta se encuentra en estado inactivo o bloqueado",
            "ACC-LOG-002"
    ),
    INSUFFICIENT_FUNDS(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "Fondos insuficientes para realizar la operación",
            "ACC-003",
            "El saldo disponible es menor al monto solicitado",
            "ACC-LOG-003"
    ),
    ACCOUNT_NUMBER_ALREADY_EXISTS(
            HttpStatus.CONFLICT,
            "El número de cuenta ya existe",
            "ACC-004",
            "Ya existe una cuenta registrada con el mismo número de cuenta",
            "ACC-LOG-004"
    ),
    INVALID_ACCOUNT_TYPE(
            HttpStatus.BAD_REQUEST,
            "El tipo de cuenta no es válido",
            "ACC-005",
            "El tipo de cuenta proporcionado no está dentro de los tipos admitidos",
            "ACC-LOG-005"
    ),
    INVALID_AMOUNT(
            HttpStatus.BAD_REQUEST,
            "El monto de la operación no es válido",
            "ACC-006",
            "El monto debe ser mayor a cero",
            "ACC-LOG-006"
    );

    private final HttpStatus status;
    private final String message;
    private final String errorCode;
    private final String internalMessage;
    private final String logCode;

    ConstantBusinessException(HttpStatus status, String message, String errorCode,
                               String internalMessage, String logCode) {
        this.status = status;
        this.message = message;
        this.errorCode = errorCode;
        this.internalMessage = internalMessage;
        this.logCode = logCode;
    }

    @Override public HttpStatus getStatus() { return status; }
    @Override public String getMessage() { return message; }
    @Override public String getErrorCode() { return errorCode; }
    @Override public String getInternalMessage() { return internalMessage; }
    @Override public String getLogCode() { return logCode; }
}
