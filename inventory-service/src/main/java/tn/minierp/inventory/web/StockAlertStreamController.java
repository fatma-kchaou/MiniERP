package tn.minierp.inventory.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tn.minierp.inventory.grpc.LowStockNotifier;
import tn.minierp.inventory.grpc.v1.LowStockAlert;
import tn.minierp.inventory.service.StockService;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * US-45 : les alertes du flux gRPC WatchLowStock relayées au navigateur en Server-Sent Events.
 * À la connexion : les produits déjà en stock bas, puis une alerte à chaque nouveau passage sous le seuil.
 */
@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Produits")
public class StockAlertStreamController {

    private static final ScheduledExecutorService HEARTBEAT = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "sse-heartbeat");
        t.setDaemon(true);
        return t;
    });

    private final LowStockNotifier notifier;
    private final StockService stock;

    public StockAlertStreamController(LowStockNotifier notifier, StockService stock) {
        this.notifier = notifier;
        this.stock = stock;
    }

    @GetMapping(value = "/low-stock/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Alertes de stock bas en direct (SSE, relais du flux gRPC WatchLowStock)")
    public SseEmitter stream() {
        SseEmitter emitter = new SseEmitter(0L);   // pas d'expiration : le navigateur garde la connexion
        Consumer<LowStockAlert> listener = alert -> send(emitter, alert);
        try {
            stock.lowStock(null).forEach(p -> send(emitter, LowStockNotifier.toAlert(p)));
        } catch (RuntimeException e) {
            emitter.completeWithError(e);
            return emitter;
        }
        notifier.addListener(listener);
        var ping = HEARTBEAT.scheduleAtFixedRate(() -> {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException e) {
                emitter.complete();
            }
        }, 25, 25, TimeUnit.SECONDS);
        Runnable cleanup = () -> {
            notifier.removeListener(listener);
            ping.cancel(false);
        };
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());
        return emitter;
    }

    private static void send(SseEmitter emitter, LowStockAlert a) {
        try {
            emitter.send(SseEmitter.event().name("low-stock").data(Map.of(
                    "productId", a.getProductId(), "sku", a.getSku(), "name", a.getName(),
                    "stockQuantity", a.getStockQuantity(), "minStockLevel", a.getMinStockLevel(),
                    "occurredAt", a.getOccurredAt()), MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            throw new IllegalStateException("Client SSE déconnecté", e);
        }
    }
}
