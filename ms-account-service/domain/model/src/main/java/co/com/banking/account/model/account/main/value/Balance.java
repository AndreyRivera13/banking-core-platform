package co.com.banking.account.model.account.main.value;

import co.com.banking.account.model.shared.exception.ecs.BusinessException;
import co.com.banking.account.model.shared.exception.ecs.ConstantBusinessException;

import java.math.BigDecimal;

/**
 * Value Object — Saldo de una cuenta bancaria.
 * Garantiza que el saldo nunca sea negativo y que los montos sean válidos.
 */
public class Balance {

    private final BigDecimal value;

    public Balance(BigDecimal value) {
        validate(value);
        this.value = value;
    }

    public static Balance zero() {
        return new Balance(BigDecimal.ZERO);
    }

    public static Balance of(BigDecimal amount) {
        return new Balance(amount);
    }

    public BigDecimal value() {
        return value;
    }

    public Balance add(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ConstantBusinessException.INVALID_AMOUNT);
        }
        return new Balance(this.value.add(amount));
    }

    public Balance subtract(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ConstantBusinessException.INVALID_AMOUNT);
        }
        if (this.value.compareTo(amount) < 0) {
            throw new BusinessException(ConstantBusinessException.INSUFFICIENT_FUNDS);
        }
        return new Balance(this.value.subtract(amount));
    }

    public boolean isGreaterThanOrEqualTo(BigDecimal amount) {
        return value.compareTo(amount) >= 0;
    }

    private void validate(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ConstantBusinessException.INVALID_AMOUNT);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Balance)) return false;
        return value.compareTo(((Balance) o).value) == 0;
    }

    @Override public int hashCode() { return value.hashCode(); }
    @Override public String toString() { return value.toPlainString(); }
}
