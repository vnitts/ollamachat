package com.example.ollma.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

@Service
public class AuthService {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{2,31}");

    private final JsonUserStore userStore;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService tokenService;

    public AuthService(
            JsonUserStore userStore,
            PasswordEncoder passwordEncoder,
            JwtTokenService tokenService) {
        this.userStore = userStore;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    public AuthTokenResponse register(RegisterRequest request) {
        String username = request == null || request.username() == null
                ? "" : request.username().trim();
        String password = request == null ? null : request.password();
        validateCredentials(username, password);
        if (!userStore.create(username, passwordEncoder.encode(password))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That username is already registered.");
        }
        return tokenService.issueToken(username);
    }

    public AuthTokenResponse login(LoginRequest request) {
        String username = request == null || request.username() == null
                ? "" : request.username().trim();
        String password = request == null ? null : request.password();
        UserRecord user = userStore.findByUsername(username).orElse(null);
        if (user == null || password == null
                || password.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(password, user.passwordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password.");
        }
        return tokenService.issueToken(user.username());
    }

    private static void validateCredentials(String username, String password) {
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Username must be 3-32 characters: letters, numbers, '.', '_' or '-', starting with a letter or number.");
        }
        if (password == null || password.length() < 8
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Password must be at least 8 characters and no more than 72 UTF-8 bytes.");
        }
    }
}
