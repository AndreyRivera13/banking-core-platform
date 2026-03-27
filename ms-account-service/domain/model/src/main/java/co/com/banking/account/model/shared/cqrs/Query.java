package co.com.banking.account.model.shared.cqrs;

import lombok.Getter;

/**
 * QUERY — Envuelve la carga útil de operaciones de lectura/consulta.
 * Siempre retorna un valor (Payload + ContextData en la respuesta).
 * Manifiesto: se usa cuando el método va a devolver información.
 */
@Getter
public class Query<T> {

    private final T payload;
    private final ContextData context;

    private Query(T payload, ContextData context) {
        this.payload = payload;
        this.context = context;
    }

    public static <T> Query<T> of(T payload, ContextData context) {
        return new Query<>(payload, context);
    }
}
