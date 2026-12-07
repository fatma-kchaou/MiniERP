package tn.minierp.analytics.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.minierp.analytics.domain.SaleNotification;

import java.util.List;

public interface SaleNotificationRepository extends JpaRepository<SaleNotification, Long> {

    boolean existsByEventId(String eventId);

    List<SaleNotification> findAllByOrderByReceivedAtDesc(Pageable page);
}
