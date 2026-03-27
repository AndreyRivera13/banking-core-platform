package co.com.banking.loan.model.loan;

import co.com.banking.loan.model.vo.LoanAmount;
import co.com.banking.loan.model.vo.InterestRate;
import co.com.banking.loan.model.vo.CreditScore;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * AGGREGATE ROOT — DDD
 *
 * Loan es la raíz del agregado. Encapsula todas las invariantes de negocio
 * y controla el acceso a las entidades internas del agregado.
 *
 * Patrones GoF aplicados:
 *   - Factory Method     : Loan.create() — encapsula la creación con invariantes
 *   - Builder (Lombok)   : construcción inmutable con toBuilder()
 *   - State Pattern      : LoanStatus.canTransitionTo() — máquina de estados
 *   - Template Method    : apply() delega cálculos a la política de crédito
 */
@Getter
@Builder(toBuilder = true)
public class Loan {

    private final String id;                  // UUID inmutable
    private final String customerId;
    private final LoanAmount amount;          // Value Object
    private final InterestRate interestRate;  // Value Object
    private final CreditScore creditScore;    // Value Object
    private final Integer termMonths;
    private final LoanStatus status;          // State Pattern
    private final String rejectionReason;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    // ─── Factory Method (GoF Creacional) ────────────────────────────────────
    /**
     * Punto de entrada único para crear un préstamo.
     * Garantiza que el estado inicial siempre sea PENDING.
     */
    public static Loan create(String customerId, LoanAmount amount,
                              CreditScore creditScore, Integer termMonths) {
        validateCreation(customerId, amount, termMonths);

        return Loan.builder()
                .id(UUID.randomUUID().toString())
                .customerId(customerId)
                .amount(amount)
                .creditScore(creditScore)
                .termMonths(termMonths)
                .status(LoanStatus.PENDING)          // Siempre empieza en PENDING
                .interestRate(InterestRate.notYetCalculated())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    // ─── State Pattern — Transiciones de estado ──────────────────────────────
    /**
     * Aprueba el préstamo asignando la tasa de interés calculada.
     * Lanza excepción si la transición no es válida.
     */
    public Loan approve(InterestRate calculatedRate) {
        status.validateTransition(LoanStatus.APPROVED);
        return this.toBuilder()
                .status(LoanStatus.APPROVED)
                .interestRate(calculatedRate)
                .updatedAt(LocalDateTime.now())
                .build();
    }

    public Loan reject(String reason) {
        status.validateTransition(LoanStatus.REJECTED);
        return this.toBuilder()
                .status(LoanStatus.REJECTED)
                .rejectionReason(reason)
                .updatedAt(LocalDateTime.now())
                .build();
    }

    public Loan disburse() {
        status.validateTransition(LoanStatus.DISBURSED);
        return this.toBuilder()
                .status(LoanStatus.DISBURSED)
                .updatedAt(LocalDateTime.now())
                .build();
    }

    public Loan cancel() {
        status.validateTransition(LoanStatus.CANCELLED);
        return this.toBuilder()
                .status(LoanStatus.CANCELLED)
                .updatedAt(LocalDateTime.now())
                .build();
    }

    // ─── Invariantes de negocio ──────────────────────────────────────────────
    private static void validateCreation(String customerId, LoanAmount amount, Integer termMonths) {
        if (customerId == null || customerId.isBlank())
            throw new IllegalArgumentException("El customerId es obligatorio");
        if (amount == null)
            throw new IllegalArgumentException("El monto del préstamo es obligatorio");
        if (termMonths == null || termMonths < 1 || termMonths > 360)
            throw new IllegalArgumentException("El plazo debe estar entre 1 y 360 meses");
    }

    // ─── Métodos de consulta ─────────────────────────────────────────────────
    public boolean isActive() {
        return status == LoanStatus.APPROVED || status == LoanStatus.DISBURSED;
    }

    public boolean isPending() {
        return status == LoanStatus.PENDING;
    }
}
