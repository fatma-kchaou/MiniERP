package com.app.erp.usecase.dto;

import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuthResponse {

    private String accessToken;
    private String refreshToken;
    private String username;
    private String role;

    // Backward compatibility constructor
    public AuthResponse(String token) {
        this.accessToken = token;
    }
}
