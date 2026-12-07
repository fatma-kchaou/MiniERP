package tn.minierp.auth.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.minierp.auth.dto.AuthDtos.*;
import tn.minierp.auth.service.AuthService;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentification", description = "Connexion, inscription et renouvellement des jetons JWT")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/login")
    @Operation(summary = "Se connecter", description = "Renvoie un access token (à mettre dans Authorization: Bearer ...) et un refresh token.")
    @ApiResponse(responseCode = "200", description = "Connexion réussie")
    @ApiResponse(responseCode = "401", description = "Identifiants incorrects")
    public TokenResponse login(@Valid @RequestBody LoginRequest req) {
        return service.login(req);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un compte client de la boutique (rôle CUSTOMER, inscription publique)")
    @ApiResponse(responseCode = "201", description = "Compte créé")
    @ApiResponse(responseCode = "409", description = "E-mail déjà utilisé")
    public UserResponse register(@Valid @RequestBody RegisterRequest req) {
        return service.register(req);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renouveler l'access token à partir du refresh token")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest req) {
        return service.refresh(req);
    }

    @GetMapping("/me")
    @Operation(summary = "Profil de l'utilisateur connecté",
            description = "L'en-tête X-User-Email est ajouté par l'API Gateway après vérification du JWT.")
    public UserResponse me(@Parameter(hidden = true) @RequestHeader("X-User-Email") String email) {
        return service.me(email);
    }
}
