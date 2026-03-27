package co.com.banking.transaction.model.transaction;

/**
 * Estado de la transacción — State Pattern.
 */
public enum TransactionStatus {
    PENDING, COMPLETED, FAILED, CANCELLED;

    public void validateTransition(TransactionStatus next) {
        boolean valid = switch (this) {
            case PENDING   -> next == COMPLETED || next == FAILED || next == CANCELLED;
            case COMPLETED, FAILED, CANCELLED -> false;
        };
        if (!valid) {
            throw new IllegalStateException("Transición inválida: " + this + " → " + next);
        }
    }
}
