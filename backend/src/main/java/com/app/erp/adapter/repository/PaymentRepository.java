package com.app.erp.adapter.repository;

import com.app.erp.domain.Payment;
import com.app.erp.domain.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findBySaleId(Long saleId);

    List<Payment> findByPurchaseId(Long purchaseId);

    List<Payment> findByStatus(PaymentStatus status);

    @Query("SELECT p FROM Payment p WHERE (:status IS NULL OR p.status = :status) "
            + "AND (:method IS NULL OR p.method = :method) "
            + "AND (:overdue = FALSE OR (p.status <> 'PAID' AND p.dueDate < CURRENT_DATE))")
    List<Payment> searchPayments(@Param("status") PaymentStatus status,
            @Param("method") com.app.erp.domain.PaymentMethod method,
            @Param("overdue") boolean overdue);

    @Query("SELECT p FROM Payment p WHERE p.dueDate < :today AND p.status <> 'PAID'")
    List<Payment> findOverdue(@Param("today") LocalDate today);
}
