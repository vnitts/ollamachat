package com.example.ollma.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Service
public class JwtTokenService {
    private final JwtEncoder jwtEncoder;
    private final Clock clock;
    private final Duration tokenLifetime;

    public JwtTokenService(
            JwtEncoder jwtEncoder,
            @Value("${app.auth.jwt.expiration-seconds:3600}") long expirationSeconds) {
        if (expirationSeconds < 1) {
            throw new IllegalArgumentException("JWT expiration must be at least one second.");
        }
        this.jwtEncoder = jwtEncoder;
        this.clock = Clock.systemUTC();
        this.tokenLifetime = Duration.ofSeconds(expirationSeconds);
    }

    public AuthTokenResponse issueToken(String username) {
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(tokenLifetime);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("ollama-chat")
                .subject(username)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AuthTokenResponse(token, "Bearer", tokenLifetime.toSeconds(), username);
    }
}
