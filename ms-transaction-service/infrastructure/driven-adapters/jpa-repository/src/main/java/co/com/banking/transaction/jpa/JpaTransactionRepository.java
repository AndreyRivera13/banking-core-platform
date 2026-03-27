package co.com.banking.transaction.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface JpaTransactionRepository extends JpaRepository<TransactionJpaEntity, String> {
    List<TransactionJpaEntity> findBySourceAccountId(String sourceAccountId);
}
