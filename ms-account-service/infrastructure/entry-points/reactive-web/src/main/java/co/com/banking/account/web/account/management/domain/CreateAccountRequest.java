package co.com.banking.account.web.account.management.domain;

import lombok.Builder;
import lombok.Getter;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** DTO de entrada para crear cuenta */
@Getter
@Builder
public class CreateAccountRequest {

    @NotBlank(message = "ownerId es requerido")
    private final String ownerId;

    @NotBlank(message = "accountNumber es requerido")
    @Pattern(regexp = "\\d{10,16}", message = "accountNumber debe tener entre 10 y 16 dígitos")
    private final String accountNumber;

    @NotBlank(message = "accountType es requerido")
    @Pattern(regexp = "SAVINGS|CHECKING|INVESTMENT", message = "accountType debe ser SAVINGS, CHECKING o INVESTMENT")
    private final String accountType;
}
