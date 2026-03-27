package co.com.banking.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import reactor.core.publisher.Mono;

/**
 * JWT AUTH FILTER — Driving Adapter (Gateway)
 *
 * CHAIN OF RESPONSIBILITY Pattern (GoF Comportamental):
 * Los filtros se encadenan: JwtAuthFilter → RateLimitFilter → RouteFilter
 * Cada filtro decide si pasa o bloquea la petición.
 *
 * PROXY Pattern (GoF Estructural):
 * El gateway actúa como proxy — intercepta todas las peticiones
 * antes de que lleguen a los microservicios internos.
 *
 * DECORATOR Pattern (GoF Estructural):
 * Resilience4j decora las rutas con CircuitBreaker y Retry
 * sin modificar la lógica de enrutamiento.
 *
 * Seguridad OWASP:
 *   A01 - Broken Access Control  : valida JWT en cada petición
 *   A07 - Authentication Failures: rate limiting para brute force
 */
@Slf4j
@Component
public class JwtAuthFilter implements GatewayFilter {

    private final JwtProvider jwtProvider;

    public JwtAuthFilter(JwtProvider jwtProvider) {
        this.jwtProvider = jwtProvider;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();

        // Endpoints públicos — no requieren autenticación
        if (isPublicEndpoint(path)) {
            return chain.filter(exchange);
        }

        String authHeader = exchange.getRequest()
                .getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.warn("Request sin JWT: path={}, ip={}",
                    path, exchange.getRequest().getRemoteAddress());
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String token = authHeader.substring(7);

        if (!jwtProvider.validateToken(token)) {
            log.warn("JWT inválido o expirado: path={}", path);
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        // Propagar userId en header interno para que los microservicios lo usen
        String userId = jwtProvider.extractUserId(token);
        String role   = jwtProvider.extractRole(token);

        ServerWebExchange enriched = exchange.mutate()
                .request(r -> r.headers(h -> {
                    h.add("X-User-Id", userId);
                    h.add("X-User-Role", role);
                }))
                .build();

        log.debug("JWT válido: userId={}, role={}, path={}", userId, role, path);
        return chain.filter(enriched);
    }

    private boolean isPublicEndpoint(String path) {
        return path.startsWith("/api/v1/auth/")
            || path.startsWith("/actuator/health")
            || path.startsWith("/actuator/info");
    }
}
