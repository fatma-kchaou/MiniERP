package tn.minierp.sales.client;

import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.minierp.analytics.grpc.v1.AnalyticsServiceGrpc;
import tn.minierp.analytics.grpc.v1.SaleLine;
import tn.minierp.analytics.grpc.v1.SaleRecord;
import tn.minierp.sales.domain.Sale;

import java.util.concurrent.TimeUnit;

/**
 * Client gRPC vers analytics-service (port 9095), généré depuis analytics.proto.
 * Non bloquant pour la vente : si les statistiques sont indisponibles, la vente est quand même enregistrée.
 */
@Component
public class AnalyticsClient {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsClient.class);

    @GrpcClient("analytics")
    private AnalyticsServiceGrpc.AnalyticsServiceBlockingStub stub;

    private final long deadlineMs;
    private final CircuitBreaker circuitBreaker;

    public AnalyticsClient(@Value("${ANALYTICS_GRPC_DEADLINE_MS:1000}") long deadlineMs,
                           CircuitBreakerRegistry circuitBreakers) {
        this.deadlineMs = deadlineMs;
        this.circuitBreaker = circuitBreakers.circuitBreaker("analytics");
    }

    /** Annulation d'une vente : analytics-service la retire de ses statistiques (non bloquant, comme recordSale). */
    public boolean recordCancellation(Sale s) {
        try {
            circuitBreaker.executeRunnable(() -> stub.withDeadlineAfter(deadlineMs, TimeUnit.MILLISECONDS)
                    .recordSale(SaleRecord.newBuilder().setSaleId(s.getId()).setInvoiceNumber(s.getInvoiceNumber())
                            .setSaleDate(s.getSaleDate().toString()).setCancelled(true).build()));
            log.info("gRPC RecordSale (annulation) {} OK", s.getInvoiceNumber());
            return true;
        } catch (StatusRuntimeException | CallNotPermittedException e) {
            log.warn("Annulation de {} non transmise aux statistiques : {}", s.getInvoiceNumber(), e.getMessage());
            return false;
        }
    }

    /** @return true si la statistique a été enregistrée */
    public boolean recordSale(Sale s) {
        try {
            circuitBreaker.executeRunnable(() -> stub.withDeadlineAfter(deadlineMs, TimeUnit.MILLISECONDS)
                    .recordSale(SaleRecord.newBuilder()
                    .setSaleId(s.getId())
                    .setInvoiceNumber(s.getInvoiceNumber())
                    .setTotalHt(s.getTotalHt().toPlainString())
                    .setTotalTva(s.getTotalTva().toPlainString())
                    .setTotalTtc(s.getTotalTtc().toPlainString())
                    .setSaleDate(s.getSaleDate().toString())
                    .addAllLines(s.getItems().stream().map(i -> SaleLine.newBuilder()
                            .setProductId(i.getProductId())
                            .setProductName(i.getProductName() == null ? "" : i.getProductName())
                            .setQuantity(i.getQuantity()).build()).toList())
                    .build()));
            log.info("gRPC RecordSale {} OK", s.getInvoiceNumber());
            return true;
        } catch (StatusRuntimeException e) {
            log.warn("gRPC RecordSale {} échoué ({}) : vente conservée sans statistique", s.getInvoiceNumber(),
                    e.getStatus().getCode());
            return false;
        } catch (CallNotPermittedException open) {
            // US-40 : repli — circuit ouvert, la vente est enregistrée sans attendre analytics-service
            log.warn("Circuit analytics OUVERT : vente {} enregistrée sans statistique", s.getInvoiceNumber());
            return false;
        }
    }
}
