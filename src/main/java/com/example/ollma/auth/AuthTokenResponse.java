package com.example.ollma.auth;

public record AuthTokenResponse(String token, String tokenType, long expiresIn, String username) {}
