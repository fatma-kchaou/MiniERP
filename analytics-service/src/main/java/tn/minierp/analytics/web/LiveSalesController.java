package tn.minierp.analytics.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tn.minierp.analytics.grpc.DailySalesBroadcaster;
import tn.minierp.analytics.grpc.v1.DailySales;
import tn.minierp.analytics.service.AnalyticsService;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * US-46 : tableau de bord des ventes en direct.
 *  - GET /report : CA HT, TVA collectée et CA TTC sur une période (rapport TVA) ;
 *  - GET /daily/stream : total du jour en Server-Sent Events, relais du flux gRPC StreamDailySales.
 */
@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Statistiques", description = "Rapport TVA et chiffre d'affaires du jour en direct")
public class LiveSalesController {

    private static final ScheduledExecutorService HEARTBEAT = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "sse-heartbeat");
        t.setDaemon(true);
        return t;
    });

    public record ReportResponse(LocalDate from, LocalDate to, long salesCount, BigDecimal revenueHt,
                                 BigDecimal vatCollected, BigDecimal revenueTtc) {
    }

    private final AnalyticsService analytics;
    private final DailySalesBroadcaster broadcaster;

    public LiveSalesController(AnalyticsService analytics, DailySalesBroadcaster broadcaster) {
        this.analytics = analytics;
        this.broadcaster = broadcaster;
    }

    @GetMapping("/report")
    @Operation(summary = "Rapport des ventes et de la TVA collectée sur une période (par défaut : aujourd'hui)")
    public ReportResponse report(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate f = from == null ? analytics.today() : from;
        LocalDate t = to == null ? f : to;
        if (t.isBefore(f)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La date de fin est avant la date de début");
        }
        AnalyticsService.Report r = analytics.report(f, t);
        return new ReportResponse(f, t, r.salesCount(), r.revenueHt(), r.vatCollected(), r.revenueTtc());
    }

    @GetMapping(value = "/daily/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Chiffre d'affaires du jour en direct (SSE, relais du flux gRPC StreamDailySales)")
    public SseEmitter daily() {
        SseEmitter emitter = new SseEmitter(0L);
        LocalDate today = analytics.today();
        AnalyticsService.Report r = analytics.report(today, today);
        send(emitter, today.toString(), r.salesCount(), r.revenueTtc().toPlainString());
        Consumer<DailySales> listener = d -> {
            if (d.getDate().equals(analytics.today().toString())) {
                send(emitter, d.getDate(), d.getSalesCount(), d.getRevenueTtc());
            }
        };
        broadcaster.addListener(listener);
        var ping = HEARTBEAT.scheduleAtFixedRate(() -> {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException e) {
                emitter.complete();
            }
        }, 25, 25, TimeUnit.SECONDS);
        Runnable cleanup = () -> {
            broadcaster.removeListener(listener);
            ping.cancel(false);
        };
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());
        return emitter;
    }

    private static void send(SseEmitter emitter, String date, long count, String revenueTtc) {
        try {
            emitter.send(SseEmitter.event().name("daily").data(Map.of("date", date, "salesCount", count,
                    "revenueTtc", new BigDecimal(revenueTtc), "at", java.time.Instant.now().toString()),
                    MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            throw new IllegalStateException("Client SSE déconnecté", e);
        }
    }
}
