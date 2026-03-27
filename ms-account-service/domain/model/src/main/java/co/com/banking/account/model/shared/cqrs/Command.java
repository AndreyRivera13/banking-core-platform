package co.com.banking.account.model.shared.cqrs;

import lombok.Getter;

/**
 * COMMAND — Envuelve la carga útil de operaciones que transforman/actualizan.
 * Nunca retorna un valor (Mono&lt;Void&gt; en entorno reactivo).
 * Manifiesto: se usa en todos los llamados a métodos fuera de la clase
 * cuando la intención es escribir/transformar.
 */
@Getter
public class Command<T> {

    private final T payload;
    private final ContextData context;

    private Command(T payload, ContextData context) {
        this.payload = payload;
        this.context = context;
    }

    public static <T> Command<T> of(T payload, ContextData context) {
        return new Command<>(payload, context);
    }
}
