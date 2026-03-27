package co.com.banking.transaction.model.transaction;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * AGGREGATE ROOT — Transaction (DDD)
 * Encapsula las invariantes de negocio de una transferencia bancaria.
 */
@Getter
@Builder(toBuilder = true)
public class Transaction {

    private final String id;
    private final String sourceAccountId;
    private final String targetAccountId;
    private final BigDecimal amount;
    private final String description;
    private final TransactionStatus status;
    private final String failureReason;
    private final LocalDateTime createdAt;
    private final LocalDateTime completedAt;

    /** Factory method */
    public static Transaction create(String sourceAccountId, String targetAccountId,
                                      BigDecimal amount, String description) {
        if (sourceAccountId.equals(targetAccountId)) {
            throw new IllegalArgumentException("Cuenta origen y destino no pueden ser iguales");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El monto debe ser mayor a cero");
        }
        return Transaction.builder()
                .id(UUID.randomUUID().toString())
                .sourceAccountId(sourceAccountId)
                .targetAccountId(targetAccountId)
                .amount(amount)
                .description(description)
                .status(TransactionStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();
    }

    public Transaction complete() {
        status.validateTransition(TransactionStatus.COMPLETED);
        return this.toBuilder()
                .status(TransactionStatus.COMPLETED)
                .completedAt(LocalDateTime.now())
                .build();
    }

    public Transaction fail(String reason) {
        status.validateTransition(TransactionStatus.FAILED);
        return this.toBuilder()
                .status(TransactionStatus.FAILED)
                .failureReason(reason)
                .completedAt(LocalDateTime.now())
                .build();
    }

    public boolean isPending() { return TransactionStatus.PENDING == status; }
}
