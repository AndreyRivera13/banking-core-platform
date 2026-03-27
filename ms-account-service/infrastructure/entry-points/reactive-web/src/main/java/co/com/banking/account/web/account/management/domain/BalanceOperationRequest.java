package co.com.banking.account.web.account.management.domain;

import lombok.Builder;
import lombok.Getter;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** DTO de entrada para operaciones de saldo */
@Getter
@Builder
public class BalanceOperationRequest {

    @NotBlank(message = "operation es requerido (DEPOSIT o WITHDRAW)")
    private final String operation;

    @NotNull(message = "amount es requerido")
    @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
    private final BigDecimal amount;
}
