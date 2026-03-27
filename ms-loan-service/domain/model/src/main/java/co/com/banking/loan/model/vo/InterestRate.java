package co.com.banking.loan.model.vo;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * VALUE OBJECT — InterestRate
 * Tasa de interés mensual del préstamo.
 */
public final class InterestRate {

    private static final BigDecimal MIN_RATE = BigDecimal.valueOf(0.5);  // 0.5% mensual
    private static final BigDecimal MAX_RATE = BigDecimal.valueOf(4.0);  // 4.0% mensual

    private final BigDecimal monthlyRate;  // Porcentaje mensual

    private InterestRate(BigDecimal monthlyRate) {
        this.monthlyRate = monthlyRate.setScale(4, RoundingMode.HALF_UP);
    }

    public static InterestRate of(BigDecimal monthlyRate) {
        if (monthlyRate.compareTo(MIN_RATE) < 0 || monthlyRate.compareTo(MAX_RATE) > 0)
            throw new IllegalArgumentException(
                "La tasa mensual debe estar entre " + MIN_RATE + "% y " + MAX_RATE + "%");
        return new InterestRate(monthlyRate);
    }

    /** Tasa especial para préstamos aún no aprobados */
    public static InterestRate notYetCalculated() {
        return new InterestRate(BigDecimal.ZERO);
    }

    public BigDecimal getMonthlyRate() { return monthlyRate; }

    public BigDecimal getAnnualRate() {
        return monthlyRate.multiply(BigDecimal.valueOf(12))
                         .setScale(2, RoundingMode.HALF_UP);
    }

    /** Calcula cuota mensual usando fórmula de amortización */
    public BigDecimal calculateMonthlyInstallment(LoanAmount principal, int termMonths) {
        // M = P * [r(1+r)^n] / [(1+r)^n - 1]
        BigDecimal r = monthlyRate.divide(BigDecimal.valueOf(100), 8, RoundingMode.HALF_UP);
        BigDecimal onePlusR = BigDecimal.ONE.add(r);
        BigDecimal factor = onePlusR.pow(termMonths);
        BigDecimal numerator = r.multiply(factor);
        BigDecimal denominator = factor.subtract(BigDecimal.ONE);
        return principal.getValue()
                .multiply(numerator.divide(denominator, 8, RoundingMode.HALF_UP))
                .setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof InterestRate that)) return false;
        return monthlyRate.compareTo(that.monthlyRate) == 0;
    }

    @Override
    public int hashCode() { return monthlyRate.stripTrailingZeros().hashCode(); }

    @Override
    public String toString() { return monthlyRate.toPlainString() + "% mensual"; }
}
