package co.com.banking.loan.r2dbc;

import co.com.banking.loan.model.gateways.CreditPolicy;
import co.com.banking.loan.model.loan.Loan;
import co.com.banking.loan.model.vo.CreditScore;
import co.com.banking.loan.model.vo.InterestRate;
import co.com.banking.loan.model.vo.LoanAmount;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;

/**
 * STRATEGY PATTERN — Implementación concreta de CreditPolicy
 *
 * StandardCreditPolicy: política para clientes en general.
 * Podría coexistir con PremiumCreditPolicy, MicroLoanCreditPolicy, etc.
 *
 * La selección de la política activa se hace en ApplicationConfig
 * mediante @ConditionalOnProperty o @Primary, sin cambiar el dominio.
 */
@Slf4j
public class StandardCreditPolicy implements CreditPolicy {

    private static final LoanAmount MAX_LOAN_LOW_SCORE    = LoanAmount.ofCOP(5_000_000);
    private static final LoanAmount MAX_LOAN_MEDIUM_SCORE = LoanAmount.ofCOP(50_000_000);
    private static final LoanAmount MAX_LOAN_HIGH_SCORE   = LoanAmount.ofCOP(200_000_000);

    @Override
    public Mono<InterestRate> evaluate(Loan loan) {
        return Mono.fromCallable(() -> {
            CreditScore score = loan.getCreditScore();
            LoanAmount amount = loan.getAmount();

            log.info("Evaluando préstamo={} con policy={}, score={}",
                    loan.getId(), getPolicyName(), score.getScore());

            // 1. Validar elegibilidad mínima
            if (!score.isEligibleForLoan())
                throw new CreditDeniedException(
                    "Score insuficiente: " + score.getScore() + " (mínimo 450)");

            // 2. Validar monto máximo según riesgo
            LoanAmount maxAllowed = getMaxAmountForScore(score);
            if (amount.isGreaterThan(maxAllowed))
                throw new CreditDeniedException(
                    "Monto " + amount + " supera el máximo permitido " + maxAllowed +
                    " para score " + score.getScore());

            // 3. Calcular tasa según riesgo crediticio
            return calculateRate(score, loan.getTermMonths());
        });
    }

    @Override
    public String getPolicyName() {
        return "STANDARD_CREDIT_POLICY";
    }

    // ─── Lógica interna de la política ──────────────────────────────────────

    private LoanAmount getMaxAmountForScore(CreditScore score) {
        return switch (score.getRisk()) {
            case LOW       -> MAX_LOAN_HIGH_SCORE;
            case MEDIUM    -> MAX_LOAN_MEDIUM_SCORE;
            case HIGH      -> MAX_LOAN_LOW_SCORE;
            case VERY_HIGH -> throw new CreditDeniedException("Riesgo muy alto — crédito denegado");
        };
    }

    private InterestRate calculateRate(CreditScore score, int termMonths) {
        // Tasa base según score (a mayor score, menor tasa)
        double baseRate = switch (score.getRisk()) {
            case LOW    -> 1.2;
            case MEDIUM -> 1.8;
            case HIGH   -> 2.5;
            default     -> 4.0;
        };

        // Ajuste por plazo (a mayor plazo, mayor riesgo)
        double termAdjustment = termMonths > 60 ? 0.3 : termMonths > 36 ? 0.15 : 0.0;

        return InterestRate.of(BigDecimal.valueOf(baseRate + termAdjustment));
    }
}
