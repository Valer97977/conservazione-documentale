package com.example.conservazione.security;

import com.example.conservazione.dto.LoginRequest;
import com.example.conservazione.dto.LoginResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;

/**
 * Minimal authentication against a single configured demo user. In a real system this would
 * be backed by a user store / identity provider; the JWT issuance mechanism stays identical.
 */
@Slf4j
@Service
public class AuthService {

    private final String username;
    private final String password;
    private final JwtService jwtService;

    public AuthService(
            @Value("${security.user.username}") String username,
            @Value("${security.user.password}") String password,
            JwtService jwtService) {
        this.username = username;
        this.password = password;
        this.jwtService = jwtService;
    }

    public LoginResponse login(LoginRequest request) {
        if (!username.equals(request.username()) || !password.equals(request.password())) {
            log.warn("Failed login attempt for username={}", request.username());
            throw new BadCredentialsException("Invalid username or password");
        }
        String token = jwtService.generateToken(request.username());
        log.info("Issued JWT for username={}", request.username());
        return LoginResponse.bearer(token, jwtService.getExpirationSeconds());
    }
}
