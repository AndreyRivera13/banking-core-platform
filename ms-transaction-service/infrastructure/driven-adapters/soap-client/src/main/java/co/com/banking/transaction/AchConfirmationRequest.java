package co.com.banking.transaction;

import lombok.Data;
import java.math.BigDecimal;

@Data public class AchConfirmationRequest {
    private String transactionId;
    private BigDecimal amount;
    private String targetBankCode;
}
