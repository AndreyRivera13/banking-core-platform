package co.com.banking.loan.model.vo;

/**
 * VALUE OBJECT — CreditScore
 * Puntaje crediticio del cliente (0–1000).
 */
public final class CreditScore {

    private final int score;

    private CreditScore(int score) {
        if (score < 0 || score > 1000)
            throw new IllegalArgumentException("El puntaje debe estar entre 0 y 1000");
        this.score = score;
    }

    public static CreditScore of(int score) {
        return new CreditScore(score);
    }

    public int getScore() { return score; }

    public CreditRisk getRisk() {
        if (score >= 750) return CreditRisk.LOW;
        if (score >= 600) return CreditRisk.MEDIUM;
        if (score >= 450) return CreditRisk.HIGH;
        return CreditRisk.VERY_HIGH;
    }

    public boolean isEligibleForLoan() {
        return score >= 450;
    }

    public enum CreditRisk { LOW, MEDIUM, HIGH, VERY_HIGH }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof CreditScore that)) return false;
        return this.score == that.score;
    }

    @Override
    public int hashCode() { return Integer.hashCode(score); }

    @Override
    public String toString() { return "CreditScore(" + score + " - " + getRisk() + ")"; }
}
