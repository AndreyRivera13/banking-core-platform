package co.com.banking.transaction.model.shared.cqrs;

import lombok.Getter;

@Getter
public class Command<T> {
    private final T payload;
    private final ContextData context;
    private Command(T payload, ContextData context) { this.payload = payload; this.context = context; }
    public static <T> Command<T> of(T payload, ContextData context) { return new Command<>(payload, context); }
}
