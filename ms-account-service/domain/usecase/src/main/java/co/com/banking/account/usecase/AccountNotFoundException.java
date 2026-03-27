package co.com.banking.account.usecase;

import co.com.banking.account.model.shared.exception.ecs.BusinessException;
import co.com.banking.account.model.shared.exception.ecs.ConstantBusinessException;

/** Excepción de cuenta no encontrada — usada por CacheStrategyUseCase */
public class AccountNotFoundException extends BusinessException {
    public AccountNotFoundException(String accountId) {
        super(ConstantBusinessException.ACCOUNT_NOT_FOUND);
    }
}
