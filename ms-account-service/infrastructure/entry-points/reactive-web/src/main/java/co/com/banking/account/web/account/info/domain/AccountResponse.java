package co.com.banking.account.web.account.info.domain;

import co.com.banking.account.model.account.main.model.Account;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** DTO de respuesta para cuenta bancaria */
@Getter
@Builder
public class AccountResponse {

    private final String id;
    private final String ownerId;
    private final String accountNumber;
    private final BigDecimal balance;
    private final String accountType;
    private final String status;
    private final LocalDateTime createdAt;

    public static AccountResponse from(Account account) {
        return AccountResponse.builder()
                .id(account.getId())
                .ownerId(account.getOwnerId())
                .accountNumber(account.getAccountNumber().value())
                .balance(account.getBalance().value())
                .accountType(account.getAccountType().name())
                .status(account.getStatus().name())
                .createdAt(account.getCreatedAt())
                .build();
    }
}
