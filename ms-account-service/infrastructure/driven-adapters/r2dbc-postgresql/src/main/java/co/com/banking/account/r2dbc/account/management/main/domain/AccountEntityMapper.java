package co.com.banking.account.r2dbc.account.management.main.domain;

import co.com.banking.account.model.account.main.model.Account;
import co.com.banking.account.model.account.main.value.AccountNumber;
import co.com.banking.account.model.account.main.value.Balance;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/** Mapper entre AccountEntity (R2DBC) y Account (dominio) */
@Component
public class AccountEntityMapper {

    public AccountEntity toEntity(Account account) {
        return AccountEntity.builder()
                .id(account.getId())
                .ownerId(account.getOwnerId())
                .accountNumber(account.getAccountNumber().value())
                .balance(account.getBalance().value())
                .accountType(account.getAccountType().name())
                .status(account.getStatus().name())
                .createdAt(account.getCreatedAt())
                .updatedAt(account.getUpdatedAt())
                .build();
    }

    public Account toDomain(AccountEntity entity) {
        return Account.builder()
                .id(entity.getId())
                .ownerId(entity.getOwnerId())
                .accountNumber(new AccountNumber(entity.getAccountNumber()))
                .balance(Balance.of(entity.getBalance() != null ? entity.getBalance() : BigDecimal.ZERO))
                .accountType(Account.AccountType.valueOf(entity.getAccountType()))
                .status(Account.AccountStatus.valueOf(entity.getStatus()))
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
