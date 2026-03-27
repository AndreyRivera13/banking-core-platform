package co.com.banking.account.model.account.main.model;

import co.com.banking.account.model.account.main.value.AccountNumber;
import co.com.banking.account.model.account.main.value.Balance;
import co.com.banking.account.model.shared.exception.ecs.BusinessException;
import co.com.banking.account.model.shared.exception.ecs.ConstantBusinessException;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * AGGREGATE ROOT — Account (DDD)
 *
 * Es la raíz del agregado cuenta bancaria.
 * Encapsula todas las invariantes de negocio: saldo, estado, operaciones.
 * Compuesto por objetos de valor: AccountNumber, Balance, AccountType.
 */
@Getter
@Builder(toBuilder = true)
public class Account {

    private final String id;
    private final String ownerId;
    private final AccountNumber accountNumber;   // Value Object
    private final Balance balance;               // Value Object
    private final AccountType accountType;       // Enum
    private final AccountStatus status;          // State pattern
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    /** Factory method — único punto de creación con invariantes de negocio */
    public static Account open(String ownerId, AccountNumber accountNumber, AccountType type) {
        if (ownerId == null || ownerId.isBlank()) {
            throw new IllegalArgumentException("El propietario no puede ser nulo");
        }
        return Account.builder()
                .id(UUID.randomUUID().toString())
                .ownerId(ownerId)
                .accountNumber(accountNumber)
                .balance(Balance.zero())
                .accountType(type)
                .status(AccountStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    /** Depositar fondos — retorna nueva instancia inmutable */
    public Account deposit(BigDecimal amount) {
        validateActive();
        return this.toBuilder()
                .balance(balance.add(amount))
                .updatedAt(LocalDateTime.now())
                .build();
    }

    /** Retirar fondos — valida suficiencia de saldo */
    public Account withdraw(BigDecimal amount) {
        validateActive();
        return this.toBuilder()
                .balance(balance.subtract(amount))
                .updatedAt(LocalDateTime.now())
                .build();
    }

    /** Bloquear cuenta */
    public Account block() {
        return this.toBuilder()
                .status(AccountStatus.BLOCKED)
                .updatedAt(LocalDateTime.now())
                .build();
    }

    /** Cerrar cuenta */
    public Account close() {
        return this.toBuilder()
                .status(AccountStatus.CLOSED)
                .updatedAt(LocalDateTime.now())
                .build();
    }

    public boolean isActive() {
        return AccountStatus.ACTIVE == status;
    }

    private void validateActive() {
        if (!isActive()) {
            throw new BusinessException(ConstantBusinessException.ACCOUNT_INACTIVE);
        }
    }

    public enum AccountStatus { ACTIVE, BLOCKED, CLOSED }

    public enum AccountType { SAVINGS, CHECKING, INVESTMENT }
}
