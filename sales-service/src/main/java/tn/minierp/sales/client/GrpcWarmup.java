package tn.minierp.sales.client;

import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tn.minierp.analytics.grpc.v1.AnalyticsServiceGrpc;
import tn.minierp.analytics.grpc.v1.ReportRequest;
import tn.minierp.inventory.grpc.v1.GetProductRequest;
import tn.minierp.inventory.grpc.v1.InventoryServiceGrpc;

import java.util.concurrent.TimeUnit;

/**
 * Au démarrage, ouvre les connexions gRPC vers inventory et analytics (appel « à vide »).
 * Sans cela, le tout premier appel d'une vente paie l'ouverture du canal HTTP/2 et peut dépasser la deadline.
 */
@Component
public class GrpcWarmup {

    private static final Logger log = LoggerFactory.getLogger(GrpcWarmup.class);

    @GrpcClient("inventory")
    private InventoryServiceGrpc.InventoryServiceBlockingStub inventory;

    @GrpcClient("analytics")
    private AnalyticsServiceGrpc.AnalyticsServiceBlockingStub analytics;

    @EventListener(ApplicationReadyEvent.class)
    public void warmUp() {
        try {
            inventory.withDeadlineAfter(15, TimeUnit.SECONDS).getProduct(GetProductRequest.newBuilder().setProductId(1).build());
        } catch (StatusRuntimeException e) {
            // NOT_FOUND est normal : seul l'établissement de la connexion compte
        }
        try {
            analytics.withDeadlineAfter(15, TimeUnit.SECONDS).getSalesReport(ReportRequest.getDefaultInstance());
        } catch (StatusRuntimeException e) {
            log.warn("Préchauffage gRPC analytics impossible : {}", e.getStatus().getCode());
        }
        log.info("Connexions gRPC préchauffées (inventory, analytics)");
    }
}
