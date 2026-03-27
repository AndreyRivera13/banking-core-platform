package co.com.banking.fraud.model.alert;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * ENTIDAD de dominio — FraudAlert
 *
 * Representa una alerta de fraude detectada.
 * Implementa Comparable para poder usarse en PriorityBlockingQueue.
 */
@Getter
@Builder(toBuilder = true)
public class FraudAlert implements Comparable<FraudAlert> {

    private final String id;
    private final String transactionId;
    private final String accountId;
    private final Severity severity;
    private final String fraudType;
    private final BigDecimal transactionAmount;
    private final AlertStatus status;
    private final String reviewerId;
    private final String resolution;
    private final LocalDateTime createdAt;
    private final LocalDateTime reviewedAt;

    // Factory Method
    public static FraudAlert create(String transactionId, String accountId,
                                     Severity severity, String fraudType,
                                     BigDecimal amount) {
        return FraudAlert.builder()
                .id(UUID.randomUUID().toString())
                .transactionId(transactionId)
                .accountId(accountId)
                .severity(severity)
                .fraudType(fraudType)
                .transactionAmount(amount)
                .status(AlertStatus.OPEN)
                .createdAt(LocalDateTime.now())
                .build();
    }

    public FraudAlert resolve(String reviewerId, String resolution) {
        return this.toBuilder()
                .status(AlertStatus.RESOLVED)
                .reviewerId(reviewerId)
                .resolution(resolution)
                .reviewedAt(LocalDateTime.now())
                .build();
    }

    public FraudAlert dismiss(String reviewerId) {
        return this.toBuilder()
                .status(AlertStatus.DISMISSED)
                .reviewerId(reviewerId)
                .reviewedAt(LocalDateTime.now())
                .build();
    }

    public boolean isCritical() {
        return severity == Severity.CRITICAL;
    }

    // Comparable para PriorityBlockingQueue: mayor severidad primero
    @Override
    public int compareTo(FraudAlert other) {
        return other.severity.ordinal() - this.severity.ordinal();
    }

    public enum Severity {
        LOW, MEDIUM, HIGH, CRITICAL
    }

    public enum AlertStatus {
        OPEN, UNDER_REVIEW, RESOLVED, DISMISSED
    }
}
