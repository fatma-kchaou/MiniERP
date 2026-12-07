package com.app.erp.usecase.service;

import com.app.erp.adapter.repository.UserRepository;
import com.app.erp.config.JwtUtil;
import com.app.erp.domain.Role;
import com.app.erp.domain.User;
import com.app.erp.usecase.dto.AuthResponse;
import com.app.erp.usecase.dto.LoginRequest;
import com.app.erp.usecase.dto.RegisterRequest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AuthenticationManager authenticationManager;

    public AuthService(UserRepository repository,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil,
            AuthenticationManager authenticationManager) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.authenticationManager = authenticationManager;
    }

    public AuthResponse register(RegisterRequest request) {
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(Role.valueOf(request.getRole().toUpperCase()));
        repository.save(user);

        String accessToken = jwtUtil.generateAccessToken(user.getUsername(), user.getRole().name());
        String refreshToken = jwtUtil.generateRefreshToken(user.getUsername(), user.getRole().name());

        return new AuthResponse(accessToken, refreshToken, user.getUsername(), user.getRole().name());
    }

    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );
        var user = repository.findByUsername(request.getUsername()).orElseThrow();

        String accessToken = jwtUtil.generateAccessToken(user.getUsername(), user.getRole().name());
        String refreshToken = jwtUtil.generateRefreshToken(user.getUsername(), user.getRole().name());

        return new AuthResponse(accessToken, refreshToken, user.getUsername(), user.getRole().name());
    }

    public AuthResponse refreshToken(String refreshToken) {
        String username = jwtUtil.extractUsername(refreshToken);
        var user = repository.findByUsername(username).orElseThrow();

        if (jwtUtil.validateToken(refreshToken, username)) {
            String newAccessToken = jwtUtil.generateAccessToken(user.getUsername(), user.getRole().name());
            String newRefreshToken = jwtUtil.generateRefreshToken(user.getUsername(), user.getRole().name());

            return new AuthResponse(newAccessToken, newRefreshToken, user.getUsername(), user.getRole().name());
        }
        throw new RuntimeException("Invalid refresh token");
    }
}
