package com.amway.assessment.lottery.infrastructure.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {

    private static final String SECRET = "amway-test-secret-key-at-least-32-bytes-long-2026";
    private final SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    @Test
    @DisplayName("Parses valid token and rejects expired, tampered, malformed, or incomplete-claim tokens")
    void shouldValidateJwtTokensStrictly() {
        JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60_000L);

        String validToken = provider.generateToken(42L, "alice", "USER");
        AuthenticatedUser parsed = provider.parseToken(validToken).orElseThrow();
        assertEquals(42L, parsed.userId());
        assertEquals("alice", parsed.username());
        assertEquals("USER", parsed.role());

        // Malformed / null / tampered tokens
        assertEquals(Optional.empty(), provider.parseToken("not.a.jwt"));
        assertEquals(Optional.empty(), provider.parseToken(null));
        assertEquals(Optional.empty(), provider.parseToken(validToken + "tampered"));

        // Expired token
        JwtTokenProvider expiredProvider = new JwtTokenProvider(SECRET, -1000L);
        String expiredToken = expiredProvider.generateToken(42L, "alice", "USER");
        assertEquals(Optional.empty(), provider.parseToken(expiredToken));

        // Token missing required claims (uid, subject, role)
        Date now = new Date();
        Date exp = new Date(now.getTime() + 60_000L);
        String missingUid = Jwts.builder().subject("alice").claim("role", "USER").expiration(exp).signWith(key).compact();
        String missingSub = Jwts.builder().claim("uid", 42L).claim("role", "USER").expiration(exp).signWith(key).compact();
        String missingRole = Jwts.builder().subject("alice").claim("uid", 42L).expiration(exp).signWith(key).compact();

        assertEquals(Optional.empty(), provider.parseToken(missingUid));
        assertEquals(Optional.empty(), provider.parseToken(missingSub));
        assertEquals(Optional.empty(), provider.parseToken(missingRole));
    }
}
