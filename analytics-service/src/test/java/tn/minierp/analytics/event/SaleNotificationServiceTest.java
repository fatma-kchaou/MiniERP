package tn.minierp.analytics.event;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tn.minierp.analytics.domain.SaleNotification;
import tn.minierp.analytics.repository.SaleNotificationRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SaleNotificationServiceTest {

    private final SaleNotificationRepository repository = mock(SaleNotificationRepository.class);
    private final SaleNotificationService service = new SaleNotificationService(repository);

    private static VenteCreeeEvent event(String id) {
        return new VenteCreeeEvent(id, "VenteCreee", 125L, "FAC-2026-000125", "ONLINE", "Fatma Kchaou",
                "fatma@exemple.tn", new BigDecimal("82.110"), "DECLAREE", Instant.now(),
                List.of(new VenteCreeeEvent.Line("Chargeur rapide USB-C 65 W", 1)));
    }

    @Test
    void enregistreLaNotificationDuClient() {
        when(repository.existsByEventId("e-1")).thenReturn(false);

        assertThat(service.handle(event("e-1"))).isTrue();

        ArgumentCaptor<SaleNotification> saved = ArgumentCaptor.forClass(SaleNotification.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getClientEmail()).isEqualTo("fatma@exemple.tn");
        assertThat(saved.getValue().getMessage())
                .contains("Bonjour Fatma Kchaou", "commande en ligne", "FAC-2026-000125", "1 × Chargeur rapide USB-C 65 W");
    }

    @Test
    void unDoublonNestTraiteQuUneFois() {
        when(repository.existsByEventId("e-1")).thenReturn(true);

        assertThat(service.handle(event("e-1"))).isFalse();
        verify(repository, never()).save(any());
    }

    @Test
    void evenementSansIdentifiantRefuse() {
        assertThatThrownBy(() -> service.handle(event(" "))).isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
    }
}
