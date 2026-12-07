package tn.minierp.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tn.minierp.auth.domain.Role;

import java.time.Instant;

public final class AuthDtos {
    private AuthDtos() {
    }

    @Schema(description = "Identifiants de connexion")
    public record LoginRequest(
            @Schema(example = "admin@minierp.tn") @NotBlank @Email String email,
            @Schema(example = "MotDePasse!1") @NotBlank String password) {
    }

    @Schema(description = "Inscription publique (boutique) : le compte créé a le rôle CUSTOMER")
    public record RegisterRequest(
            @Schema(example = "caissier@minierp.tn") @NotBlank @Email String email,
            @Schema(example = "Caissier123!") @NotBlank @Size(min = 6, max = 100) String password,
            @Schema(example = "Ali Ben Salah") @Size(max = 120) String fullName) {
    }

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    @Schema(description = "Création ou modification d'un compte par un ADMIN")
    public record UserRequest(
            @NotBlank @Email String email,
            @Size(min = 6, max = 100) String password,
            @Size(max = 120) String fullName,
            Role role,
            Boolean enabled) {
    }

    public record UserResponse(Long id, String email, String fullName, Role role, boolean enabled, Instant createdAt) {
    }

    public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresIn,
                                UserResponse user) {
    }
}
