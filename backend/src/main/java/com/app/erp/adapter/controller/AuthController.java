package com.app.erp.adapter.controller;

import com.app.erp.config.CookieUtil;
import com.app.erp.usecase.dto.AuthResponse;
import com.app.erp.usecase.dto.LoginRequest;
import com.app.erp.usecase.dto.RegisterRequest;
import com.app.erp.usecase.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService service;
    private final CookieUtil cookieUtil;

    public AuthController(AuthService service, CookieUtil cookieUtil) {
        this.service = service;
        this.cookieUtil = cookieUtil;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@RequestBody RegisterRequest request, HttpServletResponse response) {
        AuthResponse authResponse = service.register(request);
        response.addCookie(cookieUtil.createRefreshTokenCookie(authResponse.getRefreshToken()));
        return ResponseEntity.ok(authResponse);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request, HttpServletResponse response) {
        AuthResponse authResponse = service.login(request);
        response.addCookie(cookieUtil.createRefreshTokenCookie(authResponse.getRefreshToken()));
        return ResponseEntity.ok(authResponse);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refreshToken(@CookieValue(name = "refreshToken", required = false) String refreshTokenFromCookie,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletResponse response) {
        // Support both cookie and body for refresh token
        String refreshToken = refreshTokenFromCookie;
        if (refreshToken == null && body != null && body.containsKey("refreshToken")) {
            refreshToken = body.get("refreshToken");
        }

        if (refreshToken == null) {
            return ResponseEntity.badRequest().build();
        }

        AuthResponse authResponse = service.refreshToken(refreshToken);
        response.addCookie(cookieUtil.createRefreshTokenCookie(authResponse.getRefreshToken()));
        return ResponseEntity.ok(authResponse);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse response) {
        response.addCookie(cookieUtil.createExpiredRefreshTokenCookie());
        return ResponseEntity.ok().build();
    }
}
