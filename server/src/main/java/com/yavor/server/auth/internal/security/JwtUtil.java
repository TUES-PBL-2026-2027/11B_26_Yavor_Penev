package com.yavor.server.auth.internal.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtUtil {

    private static final String ISSUER = "team-management-system";

    private final SecretKey key;
    private final JwtParser jwtParser;
    private final long expirationTime;

    public JwtUtil(
            @Value("${security.jwt.secret-key}") String jwtSecret,
            @Value("${security.jwt.expiration-time}") long expirationTime
    ) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
        this.expirationTime = expirationTime;
        this.jwtParser = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(ISSUER)
                .build();
    }

    public String generateToken(UUID userId, UUID sessionId, String role, Instant sessionExpiresAt) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusMillis(expirationTime);

        if (sessionExpiresAt.isBefore(expiresAt)) {
            expiresAt = sessionExpiresAt;
        }

        return Jwts.builder()
                .issuer(ISSUER)
                .subject(userId.toString())
                .id(UUID.randomUUID().toString())
                .claim("sid", sessionId.toString())
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(key)
                .compact();
    }

    public Claims getTokenClaims(String token) {
        return jwtParser.parseSignedClaims(token).getPayload();
    }

    public long getExpirationSeconds() {
        return expirationTime / 1000;
    }
}
