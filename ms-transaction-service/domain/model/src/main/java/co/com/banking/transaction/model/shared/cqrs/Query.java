package co.com.banking.transaction.model.shared.cqrs;

import lombok.Getter;

@Getter
public class Query<T> {
    private final T payload;
    private final ContextData context;
    private Query(T payload, ContextData context) { this.payload = payload; this.context = context; }
    public static <T> Query<T> of(T payload, ContextData context) { return new Query<>(payload, context); }
}
