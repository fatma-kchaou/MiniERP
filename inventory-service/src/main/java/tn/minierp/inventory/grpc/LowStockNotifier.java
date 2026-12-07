package tn.minierp.inventory.grpc;

import io.grpc.stub.ServerCallStreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.minierp.inventory.domain.Product;
import tn.minierp.inventory.grpc.v1.LowStockAlert;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Garde la liste des clients abonnés au flux WatchLowStock et leur envoie une alerte
 * chaque fois qu'un produit passe sous son seuil.
 */
@Component
public class LowStockNotifier {

    private static final Logger log = LoggerFactory.getLogger(LowStockNotifier.class);

    private record Subscriber(ServerCallStreamObserver<LowStockAlert> stream, long categoryId) {
    }

    private final List<Subscriber> subscribers = new CopyOnWriteArrayList<>();

    /** Écouteurs internes (relais SSE vers le front, US-45) : reçoivent les mêmes alertes que les clients gRPC. */
    private final List<java.util.function.Consumer<LowStockAlert>> listeners = new CopyOnWriteArrayList<>();

    public void addListener(java.util.function.Consumer<LowStockAlert> listener) {
        listeners.add(listener);
    }

    public void removeListener(java.util.function.Consumer<LowStockAlert> listener) {
        listeners.remove(listener);
    }

    public void subscribe(ServerCallStreamObserver<LowStockAlert> stream, long categoryId) {
        Subscriber s = new Subscriber(stream, categoryId);
        subscribers.add(s);
        // Le client ferme le flux (Ctrl+C dans grpcurl, fin de l'appel) : on le retire de la liste
        stream.setOnCancelHandler(() -> {
            subscribers.remove(s);
            log.info("Abonné WatchLowStock déconnecté ({} restant(s))", subscribers.size());
        });
        log.info("Nouvel abonné WatchLowStock (catégorie {}), {} abonné(s)", categoryId == 0 ? "toutes" : categoryId,
                subscribers.size());
    }

    /** Envoie une alerte pour chaque produit en stock bas, à chaque abonné concerné. */
    public void publish(List<Product> products) {
        for (Product p : products) {
            if (!p.isLowStock()) {
                continue;
            }
            LowStockAlert alert = toAlert(p);
            for (java.util.function.Consumer<LowStockAlert> l : listeners) {
                try {
                    l.accept(alert);
                } catch (RuntimeException e) {
                    listeners.remove(l);
                }
            }
            Long cat = p.getCategory() == null ? null : p.getCategory().getId();
            for (Subscriber s : subscribers) {
                if (s.categoryId() != 0 && !Long.valueOf(s.categoryId()).equals(cat)) {
                    continue;
                }
                try {
                    if (!s.stream().isCancelled()) {
                        synchronized (s.stream()) {
                            s.stream().onNext(alert);
                        }
                    }
                } catch (RuntimeException e) {
                    subscribers.remove(s);
                }
            }
            log.info("Alerte stock bas : {} ({}) = {} / seuil {}", p.getName(), p.getSku(), p.getStockQuantity(),
                    p.getMinStockLevel());
        }
    }

    public static LowStockAlert toAlert(Product p) {
        return LowStockAlert.newBuilder()
                .setProductId(p.getId())
                .setSku(p.getSku())
                .setName(p.getName())
                .setStockQuantity(p.getStockQuantity())
                .setMinStockLevel(p.getMinStockLevel())
                .setOccurredAt(Instant.now().toString())
                .build();
    }
}
