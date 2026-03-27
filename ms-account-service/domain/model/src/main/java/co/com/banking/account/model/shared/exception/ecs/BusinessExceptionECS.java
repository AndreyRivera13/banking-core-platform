package co.com.banking.account.model.shared.exception.ecs;

import org.springframework.http.HttpStatus;
import lombok.Getter;

/**
 * Clase base del middleware ECS (Elastic Container Search).
 * Manifiesto: BusinessException debe extender esta clase.
 */
@Getter
public abstract class BusinessExceptionECS extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;
    private final String internalMessage;
    private final String logCode;

    protected BusinessExceptionECS(ErrorManagement error) {
        super(error.getMessage());
        this.status = error.getStatus();
        this.errorCode = error.getErrorCode();
        this.internalMessage = error.getInternalMessage();
        this.logCode = error.getLogCode();
    }

    protected BusinessExceptionECS(HttpStatus status, String message, String errorCode,
                                    String internalMessage, String logCode) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
        this.internalMessage = internalMessage;
        this.logCode = logCode;
    }
}
