package tn.minierp.analytics.grpc;

import io.grpc.stub.ServerCallStreamObserver;
import org.springframework.stereotype.Component;
import tn.minierp.analytics.grpc.v1.DailySales;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Abonnés au flux StreamDailySales : chacun suit un jour précis. */
@Component
public class DailySalesBroadcaster {

    private record Subscriber(ServerCallStreamObserver<DailySales> stream, LocalDate day) {
    }

    private final List<Subscriber> subscribers = new CopyOnWriteArrayList<>();

    /** Écouteurs internes (relais SSE du tableau de bord, US-46) : reçoivent chaque nouveau total. */
    private final List<java.util.function.Consumer<DailySales>> listeners = new CopyOnWriteArrayList<>();

    public void addListener(java.util.function.Consumer<DailySales> listener) {
        listeners.add(listener);
    }

    public void removeListener(java.util.function.Consumer<DailySales> listener) {
        listeners.remove(listener);
    }

    public void subscribe(ServerCallStreamObserver<DailySales> stream, LocalDate day) {
        Subscriber s = new Subscriber(stream, day);
        subscribers.add(s);
        stream.setOnCancelHandler(() -> subscribers.remove(s));
    }

    public boolean hasSubscribers(LocalDate day) {
        return !listeners.isEmpty() || subscribers.stream().anyMatch(s -> s.day().equals(day));
    }

    public void publish(LocalDate day, DailySales update) {
        for (java.util.function.Consumer<DailySales> l : listeners) {
            try {
                l.accept(update);
            } catch (RuntimeException e) {
                listeners.remove(l);
            }
        }
        for (Subscriber s : subscribers) {
            if (!s.day().equals(day) || s.stream().isCancelled()) {
                continue;
            }
            try {
                synchronized (s.stream()) {
                    s.stream().onNext(update);
                }
            } catch (RuntimeException e) {
                subscribers.remove(s);
            }
        }
    }
}
