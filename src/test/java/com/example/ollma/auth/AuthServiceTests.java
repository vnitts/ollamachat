package com.example.ollma.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthServiceTests {
    @TempDir
    Path temporaryDirectory;

    @Test
    void registrationStoresOnlyHashAndLoginIgnoresUsernameCase() {
        JsonUserStore store = new JsonUserStore(
                new ObjectMapper(), temporaryDirectory.resolve("users.json").toString());
        store.load();
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        JwtTokenService tokenService = mock(JwtTokenService.class);
        AuthTokenResponse token = new AuthTokenResponse("signed-token", "Bearer", 3600, "Alice");
        when(tokenService.issueToken("Alice")).thenReturn(token);
        AuthService authService = new AuthService(store, passwordEncoder, tokenService);

        AuthTokenResponse registered = authService.register(new RegisterRequest("Alice", "local-password"));
        UserRecord storedUser = store.findByUsername("alice").orElseThrow();
        AuthTokenResponse loggedIn = authService.login(new LoginRequest("ALICE", "local-password"));

        assertEquals(token, registered);
        assertEquals(token, loggedIn);
        assertFalse(storedUser.passwordHash().equals("local-password"));
        assertTrue(passwordEncoder.matches("local-password", storedUser.passwordHash()));
    }

    @Test
    void duplicateRegistrationAndInvalidLoginAreRejected() {
        JsonUserStore store = new JsonUserStore(
                new ObjectMapper(), temporaryDirectory.resolve("users.json").toString());
        store.load();
        AuthService authService = new AuthService(
                store, new BCryptPasswordEncoder(), mock(JwtTokenService.class));
        authService.register(new RegisterRequest("Alice", "local-password"));

        ResponseStatusException duplicate = assertThrows(
                ResponseStatusException.class,
                () -> authService.register(new RegisterRequest("alice", "different-password")));
        ResponseStatusException invalidLogin = assertThrows(
                ResponseStatusException.class,
                () -> authService.login(new LoginRequest("Alice", "wrong-password")));

        assertEquals(HttpStatus.CONFLICT, duplicate.getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, invalidLogin.getStatusCode());
    }
}
