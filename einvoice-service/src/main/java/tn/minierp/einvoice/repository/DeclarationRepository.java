package tn.minierp.einvoice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.minierp.einvoice.domain.Declaration;

import java.util.Optional;

public interface DeclarationRepository extends JpaRepository<Declaration, Long> {
    Optional<Declaration> findByDeclarationNumber(String number);
    boolean existsByInvoiceNumber(String invoiceNumber);
}
