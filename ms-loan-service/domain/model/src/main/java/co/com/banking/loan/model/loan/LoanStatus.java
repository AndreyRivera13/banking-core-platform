package co.com.banking.loan.model.loan;

/**
 * STATE PATTERN (GoF Comportamental)
 *
 * Define las transiciones válidas entre estados del préstamo.
 * Cada estado conoce a qué otros estados puede ir.
 *
 * Máquina de estados:
 *
 *   PENDING ──► APPROVED ──► DISBURSED
 *      │            │
 *      ▼            ▼
 *   REJECTED    CANCELLED
 */
public enum LoanStatus {

    PENDING {
        @Override
        public boolean canTransitionTo(LoanStatus next) {
            return next == APPROVED || next == REJECTED || next == CANCELLED;
        }
    },
    APPROVED {
        @Override
        public boolean canTransitionTo(LoanStatus next) {
            return next == DISBURSED || next == CANCELLED;
        }
    },
    DISBURSED {
        @Override
        public boolean canTransitionTo(LoanStatus next) {
            return false; // Estado terminal
        }
    },
    REJECTED {
        @Override
        public boolean canTransitionTo(LoanStatus next) {
            return false; // Estado terminal
        }
    },
    CANCELLED {
        @Override
        public boolean canTransitionTo(LoanStatus next) {
            return false; // Estado terminal
        }
    };

    public abstract boolean canTransitionTo(LoanStatus next);

    /**
     * Valida la transición y lanza excepción si no es válida.
     * Llamado desde el Aggregate Root para centralizar la validación.
     */
    public void validateTransition(LoanStatus next) {
        if (!canTransitionTo(next)) {
            throw new InvalidLoanStatusTransitionException(
                String.format("Transición inválida: %s → %s", this.name(), next.name())
            );
        }
    }
}
