package com.example.ollma.auth;

import com.example.ollma.config.JwtConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtTokenServiceTests {
    private static final String SECRET = "a-local-test-secret-with-at-least-32-bytes";

    @Test
    void issuesSignedTokenWithUsernameAndConfiguredExpiry() {
        JwtConfiguration configuration = new JwtConfiguration();
        var key = configuration.jwtSecretKey(SECRET);
        JwtEncoder encoder = configuration.jwtEncoder(key);
        JwtDecoder decoder = configuration.jwtDecoder(key);
        JwtTokenService tokenService = new JwtTokenService(encoder, 3600);

        AuthTokenResponse response = tokenService.issueToken("alice");
        var decoded = decoder.decode(response.token());

        assertEquals("alice", decoded.getSubject());
        assertEquals(3600, response.expiresIn());
        assertEquals(3600, decoded.getExpiresAt().getEpochSecond() - decoded.getIssuedAt().getEpochSecond());
    }

    @Test
    void rejectsSigningSecretShorterThan256Bits() {
        JwtConfiguration configuration = new JwtConfiguration();

        assertThrows(IllegalStateException.class, () -> configuration.jwtSecretKey("short"));
    }

    @Test
    void decoderRejectsExpiredToken() {
        JwtConfiguration configuration = new JwtConfiguration();
        var key = configuration.jwtSecretKey(SECRET);
        JwtEncoder encoder = configuration.jwtEncoder(key);
        JwtDecoder decoder = configuration.jwtDecoder(key);
        Instant now = Instant.now();
        JwtClaimsSet expiredClaims = JwtClaimsSet.builder()
                .subject("alice")
                .issuedAt(now.minusSeconds(180))
                .expiresAt(now.minusSeconds(120))
                .build();
        String expiredToken = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), expiredClaims)).getTokenValue();

        assertThrows(JwtException.class, () -> decoder.decode(expiredToken));
    }
}
