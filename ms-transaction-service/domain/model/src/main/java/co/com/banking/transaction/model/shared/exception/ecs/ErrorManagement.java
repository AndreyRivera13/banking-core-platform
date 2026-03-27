package co.com.banking.transaction.model.shared.exception.ecs;

import org.springframework.http.HttpStatus;

public interface ErrorManagement {
    HttpStatus getStatus();
    String getMessage();
    String getErrorCode();
    String getInternalMessage();
    String getLogCode();
}
