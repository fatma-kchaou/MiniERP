package tn.minierp.auth.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.minierp.auth.dto.AuthDtos.UserRequest;
import tn.minierp.auth.dto.AuthDtos.UserResponse;
import tn.minierp.auth.service.AuthService;

import java.util.List;

/** Gestion des comptes. L'accès est réservé au rôle ADMIN (contrôle fait par l'API Gateway). */
@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Utilisateurs", description = "Gestion des comptes (rôle ADMIN)")
public class UserController {

    private final AuthService service;

    public UserController(AuthService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister les comptes")
    public List<UserResponse> list() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'un compte")
    public UserResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un compte avec un rôle (ADMIN, MANAGER, CASHIER)")
    public UserResponse create(@Valid @RequestBody UserRequest req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un compte (mot de passe optionnel)")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UserRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un compte")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
