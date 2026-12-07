package com.app.erp.usecase.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Service for generating sequential invoice numbers using a database sequence.
 * Format: INV-YYYY-#####
 */
@Service
public class InvoiceNumberService {

    @PersistenceContext
    private EntityManager entityManager;

    /**
     * Generates the next invoice number in the format INV-YYYY-##### Uses a
     * PostgreSQL sequence for thread-safe sequential numbering.
     */
    @Transactional
    public String generateNextInvoiceNumber() {
        // Create sequence if it doesn't exist (idempotent)
        try {
            entityManager.createNativeQuery(
                    "CREATE SEQUENCE IF NOT EXISTS invoice_number_seq START WITH 1 INCREMENT BY 1"
            ).executeUpdate();
        } catch (Exception e) {
            // Sequence might already exist, which is fine
        }

        // Get next value from sequence
        Query query = entityManager.createNativeQuery("SELECT nextval('invoice_number_seq')");
        Number nextVal = (Number) query.getSingleResult();

        String year = String.valueOf(LocalDateTime.now().getYear());
        return String.format("INV-%s-%05d", year, nextVal.longValue());
    }
}
