package tn.minierp.auth.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.auth.domain.AppUser;
import tn.minierp.auth.domain.Role;
import tn.minierp.auth.dto.AuthDtos.*;
import tn.minierp.auth.exception.BusinessException;
import tn.minierp.auth.exception.ResourceNotFoundException;
import tn.minierp.auth.repository.UserRepository;
import tn.minierp.auth.security.JwtService;

import java.util.List;

@Service
@Transactional
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    public TokenResponse login(LoginRequest req) {
        AppUser u = users.findByEmailIgnoreCase(req.email())
                .filter(x -> encoder.matches(req.password(), x.getPassword()))
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "E-mail ou mot de passe incorrect"));
        if (!u.isEnabled()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Compte désactivé");
        }
        return tokens(u);
    }

    public UserResponse register(RegisterRequest req) {
        AppUser u = new AppUser();
        u.setEmail(req.email());
        u.setFullName(req.fullName());
        u.setPassword(req.password());
        u.setRole(Role.CUSTOMER);   // inscription publique = client de la boutique, jamais un employé
        return toResponse(save(u, true));
    }

    public TokenResponse refresh(RefreshRequest req) {
        try {
            Claims c = jwt.parse(req.refreshToken());
            if (!"refresh".equals(c.get("type"))) {
                throw new BusinessException(HttpStatus.UNAUTHORIZED, "Ce n'est pas un refresh token");
            }
            AppUser u = users.findByEmailIgnoreCase(c.getSubject())
                    .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "Utilisateur inconnu"));
            return tokens(u);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Refresh token invalide ou expiré");
        }
    }

    @Transactional(readOnly = true)
    public UserResponse me(String email) {
        return users.findByEmailIgnoreCase(email).map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", email));
    }

    // ---------- gestion des comptes (ADMIN) ----------

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return users.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return toResponse(get(id));
    }

    public UserResponse create(UserRequest req) {
        if (req.password() == null || req.password().isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Le mot de passe est obligatoire");
        }
        AppUser u = new AppUser();
        u.setEmail(req.email());
        u.setFullName(req.fullName());
        u.setPassword(req.password());
        u.setRole(req.role() == null ? Role.CASHIER : req.role());
        u.setEnabled(req.enabled() == null || req.enabled());
        return toResponse(save(u, true));
    }

    public UserResponse update(Long id, UserRequest req) {
        AppUser u = get(id);
        if (!u.getEmail().equalsIgnoreCase(req.email()) && users.existsByEmailIgnoreCase(req.email())) {
            throw new BusinessException(HttpStatus.CONFLICT, "Cet e-mail est déjà utilisé");
        }
        u.setEmail(req.email().toLowerCase());
        u.setFullName(req.fullName());
        if (req.role() != null) u.setRole(req.role());
        if (req.enabled() != null) u.setEnabled(req.enabled());
        if (req.password() != null && !req.password().isBlank()) u.setPassword(encoder.encode(req.password()));
        return toResponse(u);
    }

    public void delete(Long id) {
        users.delete(get(id));
    }

    // ---------- utilitaires ----------

    private AppUser save(AppUser u, boolean encodePassword) {
        if (users.existsByEmailIgnoreCase(u.getEmail())) {
            throw new BusinessException(HttpStatus.CONFLICT, "Cet e-mail est déjà utilisé");
        }
        u.setEmail(u.getEmail().toLowerCase());
        if (encodePassword) u.setPassword(encoder.encode(u.getPassword()));
        return users.save(u);
    }

    private AppUser get(Long id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("Utilisateur", id));
    }

    private TokenResponse tokens(AppUser u) {
        return new TokenResponse(jwt.accessToken(u), jwt.refreshToken(u), "Bearer", jwt.getAccessValiditySeconds(),
                toResponse(u));
    }

    private UserResponse toResponse(AppUser u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.isEnabled(), u.getCreatedAt());
    }
}
