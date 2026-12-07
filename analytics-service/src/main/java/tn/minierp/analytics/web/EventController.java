package tn.minierp.analytics.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.minierp.analytics.domain.SaleNotification;
import tn.minierp.analytics.event.SaleNotificationService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/analytics/events")
@Tag(name = "Événements (RabbitMQ)",
        description = "Événements VenteCreee reçus de RabbitMQ (publiés par sales-service) et notifications client préparées.")
public class EventController {

    private final SaleNotificationService notifications;

    public EventController(SaleNotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    @Operation(summary = "Derniers événements VenteCreee reçus (ADMIN, MANAGER)")
    public List<SaleNotification> latest(
            @Parameter(description = "Nombre d'événements (1 à 100)") @RequestParam(defaultValue = "20") int limit) {
        return notifications.latest(limit);
    }
}
