package tn.minierp.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.minierp.auth.domain.AppUser;

import java.util.Optional;

public interface UserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
}
