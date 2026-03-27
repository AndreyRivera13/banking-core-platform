package co.com.banking.transaction.jpa;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
@Entity @Table(name = "transactions")
public class TransactionJpaEntity {
    @Id private String id;
    @Column(name = "source_account_id", nullable = false) private String sourceAccountId;
    @Column(name = "target_account_id", nullable = false) private String targetAccountId;
    @Column(nullable = false, precision = 20, scale = 2) private BigDecimal amount;
    private String description;
    @Column(nullable = false) private String status;
    @Column(name = "failure_reason") private String failureReason;
    @Column(name = "created_at") private LocalDateTime createdAt;
    @Column(name = "completed_at") private LocalDateTime completedAt;
}
