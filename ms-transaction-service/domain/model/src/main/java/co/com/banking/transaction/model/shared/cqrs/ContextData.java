package co.com.banking.transaction.model.shared.cqrs;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ContextData {
    private final String messageId;
    private final String xRequestId;

    public static ContextData of(String messageId, String xRequestId) {
        return ContextData.builder()
                .messageId(messageId)
                .xRequestId(xRequestId != null && !xRequestId.isBlank() ? xRequestId : messageId)
                .build();
    }
}
