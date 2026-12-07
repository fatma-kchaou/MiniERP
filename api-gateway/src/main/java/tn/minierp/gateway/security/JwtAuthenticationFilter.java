package tn.minierp.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Vérifie le JWT de chaque requête, contrôle le rôle, puis transmet l'identité aux services
 * par les en-têtes X-User-Email et X-User-Role.
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final AntPathMatcher PATHS = new AntPathMatcher();

    /** Routes accessibles sans jeton. */
    private static final List<String> PUBLIC = List.of(
            "/api/v1/auth/login", "/api/v1/auth/register", "/api/v1/auth/refresh",
            "/actuator/**", "/swagger-ui.html", "/swagger-ui/**", "/webjars/**", "/v3/api-docs/**", "/docs/**");

    private static final Set<String> MANAGERS = Set.of("ADMIN", "MANAGER");

    private final SecretKey key;

    public JwtAuthenticationFilter(@Value("${JWT_SECRET}") String secret) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest req = exchange.getRequest();
        String path = req.getPath().value();
        boolean publicCatalog = req.getMethod() == HttpMethod.GET
                && (PATHS.match("/api/v1/catalog/**", path) || PATHS.match("/api/v1/recommendations/**", path));
        if (req.getMethod() == HttpMethod.OPTIONS || publicCatalog || PUBLIC.stream().anyMatch(p -> PATHS.match(p, path))) {
            return chain.filter(exchange.mutate().request(strip(req)).build());
        }
        String header = req.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return error(exchange, HttpStatus.UNAUTHORIZED, "Jeton JWT manquant (en-tête Authorization: Bearer ...)");
        }
        Claims claims;
        try {
            claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(header.substring(7)).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            return error(exchange, HttpStatus.UNAUTHORIZED, "Jeton JWT invalide ou expiré");
        }
        if (!"access".equals(claims.get("type"))) {
            return error(exchange, HttpStatus.UNAUTHORIZED, "Utilisez l'access token, pas le refresh token");
        }
        String role = String.valueOf(claims.get("role"));
        if (!allowed(path, req.getMethod(), role)) {
            log.info("Accès refusé : {} {} pour le rôle {}", req.getMethod(), path, role);
            return error(exchange, HttpStatus.FORBIDDEN, "Votre rôle (" + role + ") ne permet pas cette action");
        }
        ServerHttpRequest forwarded = strip(req).mutate()
                .header("X-User-Email", claims.getSubject())
                .header("X-User-Role", role)
                .build();
        return chain.filter(exchange.mutate().request(forwarded).build());
    }

    /** Règles d'accès par rôle. */
    static boolean allowed(String path, HttpMethod method, String role) {
        // Boutique en ligne : un client (CUSTOMER) n'accède qu'à ses commandes et à son profil, jamais à l'ERP
        boolean orders = PATHS.match("/api/v1/orders", path) || PATHS.match("/api/v1/orders/**", path);
        if ("CUSTOMER".equals(role)) {
            return orders || PATHS.match("/api/v1/auth/me", path) || PATHS.match("/api/v1/catalog/**", path);
        }
        if (orders) {
            return false;                                // les employés ne passent pas commande en ligne
        }
        if (PATHS.match("/api/v1/company", path) && method != HttpMethod.GET) {
            return "ADMIN".equals(role);                 // informations de l'entreprise : modification ADMIN
        }
        if (PATHS.match("/api/v1/users/**", path)) {
            return "ADMIN".equals(role);
        }
        if (PATHS.match("/api/v1/suppliers/**", path) || PATHS.match("/api/v1/purchases/**", path)) {
            return MANAGERS.contains(role);
        }
        if (PATHS.match("/api/v1/analytics/ai/demo-data", path)) {
            return "ADMIN".equals(role);                 // créer / effacer les données de démonstration
        }
        if (PATHS.match("/api/v1/analytics/**", path)) {
            return MANAGERS.contains(role);              // statistiques et IA : pas pour les caissiers
        }
        boolean catalog = PATHS.match("/api/v1/products/**", path) || PATHS.match("/api/v1/categories/**", path);
        if (catalog && method != HttpMethod.GET) {
            return MANAGERS.contains(role);
        }
        return true; // clients, ventes, lecture du catalogue, /auth/me : tout utilisateur connecté
    }

    /** Empêche un client de falsifier les en-têtes d'identité. */
    private static ServerHttpRequest strip(ServerHttpRequest req) {
        return req.mutate().headers(h -> {
            h.remove("X-User-Email");
            h.remove("X-User-Role");
        }).build();
    }

    private static Mono<Void> error(ServerWebExchange exchange, HttpStatus status, String message) {
        ServerHttpResponse res = exchange.getResponse();
        res.setStatusCode(status);
        res.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = String.format("{\"timestamp\":\"%s\",\"status\":%d,\"error\":\"%s\",\"message\":\"%s\",\"path\":\"%s\"}",
                Instant.now(), status.value(), status.getReasonPhrase(), message.replace("\"", "'"),
                exchange.getRequest().getPath().value());
        DataBuffer buffer = res.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return res.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
