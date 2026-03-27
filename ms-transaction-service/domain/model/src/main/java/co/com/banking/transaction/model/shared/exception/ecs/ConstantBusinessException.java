package co.com.banking.transaction.model.shared.exception.ecs;

import org.springframework.http.HttpStatus;

public enum ConstantBusinessException implements ErrorManagement {

    TRANSACTION_NOT_FOUND(HttpStatus.NOT_FOUND,
            "La transacción no fue encontrada", "TRX-001",
            "No se encontró la transacción con el ID proporcionado", "TRX-LOG-001"),
    INSUFFICIENT_FUNDS(HttpStatus.UNPROCESSABLE_ENTITY,
            "Fondos insuficientes para realizar la transferencia", "TRX-002",
            "El saldo de la cuenta origen es insuficiente", "TRX-LOG-002"),
    SAME_ACCOUNT_TRANSFER(HttpStatus.BAD_REQUEST,
            "No se puede transferir a la misma cuenta", "TRX-003",
            "La cuenta origen y destino son iguales", "TRX-LOG-003"),
    INVALID_AMOUNT(HttpStatus.BAD_REQUEST,
            "El monto de la transferencia no es válido", "TRX-004",
            "El monto debe ser mayor a cero", "TRX-LOG-004"),
    ACCOUNT_NOT_FOUND(HttpStatus.NOT_FOUND,
            "La cuenta bancaria no fue encontrada", "TRX-005",
            "No se encontró la cuenta con el ID proporcionado", "TRX-LOG-005");

    private final HttpStatus status;
    private final String message;
    private final String errorCode;
    private final String internalMessage;
    private final String logCode;

    ConstantBusinessException(HttpStatus status, String message, String errorCode,
                               String internalMessage, String logCode) {
        this.status = status; this.message = message; this.errorCode = errorCode;
        this.internalMessage = internalMessage; this.logCode = logCode;
    }

    @Override public HttpStatus getStatus() { return status; }
    @Override public String getMessage() { return message; }
    @Override public String getErrorCode() { return errorCode; }
    @Override public String getInternalMessage() { return internalMessage; }
    @Override public String getLogCode() { return logCode; }
}
