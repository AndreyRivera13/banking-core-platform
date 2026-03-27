package co.com.banking.account.model.shared.cqrs;

import lombok.Builder;
import lombok.Getter;

/**
 * CONTEXT-DATA — Metainformación de trazabilidad.
 * Sigue el manifiesto: debe contener messageId y xRequestId.
 * Es inmutable y se carga al inicio de cada petición.
 */
@Getter
@Builder
public class ContextData {

    /** Identificador único de la transacción (header message-id). */
    private final String messageId;

    /** Identificador para trazabilidad en ISTIO (header x-request-id). */
    private final String xRequestId;

    public static ContextData of(String messageId, String xRequestId) {
        return ContextData.builder()
                .messageId(messageId)
                .xRequestId(xRequestId != null && !xRequestId.isBlank() ? xRequestId : messageId)
                .build();
    }
}
