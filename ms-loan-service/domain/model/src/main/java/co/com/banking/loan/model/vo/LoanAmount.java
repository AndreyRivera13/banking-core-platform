package co.com.banking.loan.model.vo;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * VALUE OBJECT — DDD
 *
 * LoanAmount representa el monto del préstamo.
 * Características de un Value Object:
 *   - Inmutable (sin setters, campos final)
 *   - Se compara por valor, no por referencia (equals/hashCode)
 *   - Auto-validante (invariantes en el constructor)
 *   - Sin identidad propia
 */
public final class LoanAmount {

    private static final BigDecimal MIN_AMOUNT = BigDecimal.valueOf(500_000);    // $500k COP
    private static final BigDecimal MAX_AMOUNT = BigDecimal.valueOf(500_000_000); // $500M COP

    private final BigDecimal value;
    private final String currency;

    private LoanAmount(BigDecimal value, String currency) {
        validateAmount(value);
        this.value = value.setScale(2, RoundingMode.HALF_UP);
        this.currency = currency;
    }

    // ─── Factory Methods ─────────────────────────────────────────────────────
    public static LoanAmount of(BigDecimal value) {
        return new LoanAmount(value, "COP");
    }

    public static LoanAmount of(BigDecimal value, String currency) {
        return new LoanAmount(value, currency);
    }

    public static LoanAmount ofCOP(long value) {
        return new LoanAmount(BigDecimal.valueOf(value), "COP");
    }

    // ─── Operaciones de dominio ──────────────────────────────────────────────
    public LoanAmount add(LoanAmount other) {
        assertSameCurrency(other);
        return new LoanAmount(this.value.add(other.value), this.currency);
    }

    public boolean isGreaterThan(LoanAmount other) {
        assertSameCurrency(other);
        return this.value.compareTo(other.value) > 0;
    }

    // ─── Getters ─────────────────────────────────────────────────────────────
    public BigDecimal getValue() { return value; }
    public String getCurrency() { return currency; }

    // ─── Validación ──────────────────────────────────────────────────────────
    private void validateAmount(BigDecimal value) {
        if (value == null)
            throw new IllegalArgumentException("El monto no puede ser nulo");
        if (value.compareTo(BigDecimal.ZERO) <= 0)
            throw new IllegalArgumentException("El monto debe ser positivo");
        if (value.compareTo(MIN_AMOUNT) < 0)
            throw new IllegalArgumentException(
                "El monto mínimo es " + MIN_AMOUNT.toPlainString() + " COP");
        if (value.compareTo(MAX_AMOUNT) > 0)
            throw new IllegalArgumentException(
                "El monto máximo es " + MAX_AMOUNT.toPlainString() + " COP");
    }

    private void assertSameCurrency(LoanAmount other) {
        if (!this.currency.equals(other.currency))
            throw new IllegalArgumentException("No se pueden operar monedas distintas");
    }

    // ─── equals/hashCode por valor (no por referencia) ───────────────────────
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LoanAmount that)) return false;
        return value.compareTo(that.value) == 0 && currency.equals(that.currency);
    }

    @Override
    public int hashCode() {
        return 31 * value.stripTrailingZeros().hashCode() + currency.hashCode();
    }

    @Override
    public String toString() {
        return String.format("%s %.2f", currency, value);
    }
}
