package tn.minierp.auth.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tn.minierp.auth.domain.AppUser;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

/** Création et lecture des jetons JWT. La clé vient UNIQUEMENT de la variable JWT_SECRET. */
@Service
public class JwtService {

    private final SecretKey key;
    private final long accessValiditySeconds;
    private final long refreshValiditySeconds;

    public JwtService(@Value("${JWT_SECRET}") String secret,
                      @Value("${JWT_ACCESS_VALIDITY_SECONDS:3600}") long accessValiditySeconds,
                      @Value("${JWT_REFRESH_VALIDITY_SECONDS:604800}") long refreshValiditySeconds) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.accessValiditySeconds = accessValiditySeconds;
        this.refreshValiditySeconds = refreshValiditySeconds;
    }

    public String accessToken(AppUser user) {
        return build(user, "access", accessValiditySeconds);
    }

    public String refreshToken(AppUser user) {
        return build(user, "refresh", refreshValiditySeconds);
    }

    public long getAccessValiditySeconds() {
        return accessValiditySeconds;
    }

    /** Lit un jeton ; lève une exception s'il est invalide ou expiré. */
    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    private String build(AppUser user, String type, long validity) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("uid", user.getId())
                .claim("role", user.getRole().name())
                .claim("type", type)
                .issuer("minierp-auth")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(validity)))
                .signWith(key)
                .compact();
    }
}
