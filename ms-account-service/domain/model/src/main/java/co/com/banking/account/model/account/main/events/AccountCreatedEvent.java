package co.com.banking.account.model.account.main.events;

import lombok.Builder;
import lombok.Getter;
import java.time.LocalDateTime;

/** Evento de dominio: cuenta creada */
@Getter
@Builder
public class AccountCreatedEvent {
    private final String accountId;
    private final String ownerId;
    private final String accountNumber;
    private final String accountType;
    private final LocalDateTime occurredAt;

    public static AccountCreatedEvent of(co.com.banking.account.model.account.main.model.Account account) {
        return AccountCreatedEvent.builder()
                .accountId(account.getId())
                .ownerId(account.getOwnerId())
                .accountNumber(account.getAccountNumber().value())
                .accountType(account.getAccountType().name())
                .occurredAt(LocalDateTime.now())
                .build();
    }
}
