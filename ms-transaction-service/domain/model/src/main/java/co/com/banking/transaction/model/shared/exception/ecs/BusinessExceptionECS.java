package co.com.banking.transaction.model.shared.exception.ecs;

import org.springframework.http.HttpStatus;
import lombok.Getter;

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
}
