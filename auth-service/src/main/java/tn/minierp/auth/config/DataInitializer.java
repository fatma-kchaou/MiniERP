package tn.minierp.auth.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import tn.minierp.auth.domain.AppUser;
import tn.minierp.auth.domain.Role;
import tn.minierp.auth.repository.UserRepository;

/**
 * Crée au démarrage les comptes définis dans le fichier .env (ADMIN_EMAIL / ADMIN_PASSWORD, USER_EMAIL / USER_PASSWORD).
 * Aucun identifiant n'est écrit dans le code.
 */
@Component
@org.springframework.core.annotation.Order(1)
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String adminEmail, adminPassword, userEmail, userPassword;

    public DataInitializer(UserRepository users, PasswordEncoder encoder,
                           @Value("${ADMIN_EMAIL:}") String adminEmail, @Value("${ADMIN_PASSWORD:}") String adminPassword,
                           @Value("${USER_EMAIL:}") String userEmail, @Value("${USER_PASSWORD:}") String userPassword) {
        this.users = users;
        this.encoder = encoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.userEmail = userEmail;
        this.userPassword = userPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed(adminEmail, adminPassword, "Administrateur", Role.ADMIN);
        seed(userEmail, userPassword, "Utilisateur", Role.CASHIER);
    }

    private void seed(String email, String password, String name, Role role) {
        if (email.isBlank() || password.isBlank() || users.existsByEmailIgnoreCase(email)) {
            return;
        }
        AppUser u = new AppUser();
        u.setEmail(email.toLowerCase());
        u.setPassword(encoder.encode(password));
        u.setFullName(name);
        u.setRole(role);
        users.save(u);
        log.info("Compte {} créé depuis la configuration ({})", role, email);
    }
}
