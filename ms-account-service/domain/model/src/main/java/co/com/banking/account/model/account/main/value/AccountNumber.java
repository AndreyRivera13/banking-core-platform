package co.com.banking.account.model.account.main.value;

import co.com.banking.account.model.shared.exception.ecs.BusinessException;
import co.com.banking.account.model.shared.exception.ecs.ConstantBusinessException;

/**
 * Value Object — Número de cuenta bancaria.
 * Encapsula la lógica de validación del formato de cuenta.
 */
public class AccountNumber {

    private final String value;

    public AccountNumber(String value) {
        validate(value);
        this.value = value;
    }

    public String value() {
        return value;
    }

    private void validate(String number) {
        if (number == null || !number.matches("\\d{10,16}")) {
            throw new BusinessException(ConstantBusinessException.INVALID_ACCOUNT_TYPE);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AccountNumber)) return false;
        return value.equals(((AccountNumber) o).value);
    }

    @Override public int hashCode() { return value.hashCode(); }
    @Override public String toString() { return value; }
}
