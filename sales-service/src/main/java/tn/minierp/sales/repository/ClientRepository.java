package tn.minierp.sales.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.minierp.sales.domain.Client;

import java.util.List;

public interface ClientRepository extends JpaRepository<Client, Long> {
    List<Client> findByNameContainingIgnoreCaseOrderByName(String name);

    java.util.Optional<Client> findFirstByEmailIgnoreCaseOrderByIdAsc(String email);
    boolean existsByEmailIgnoreCase(String email);
}
