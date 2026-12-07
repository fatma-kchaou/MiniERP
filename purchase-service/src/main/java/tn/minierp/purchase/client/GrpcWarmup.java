package tn.minierp.purchase.client;

import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tn.minierp.inventory.grpc.v1.GetProductRequest;
import tn.minierp.inventory.grpc.v1.InventoryServiceGrpc;

import java.util.concurrent.TimeUnit;

/** Ouvre la connexion gRPC vers inventory-service au démarrage, pour que la première réception ne dépasse pas la deadline. */
@Component
public class GrpcWarmup {

    private static final Logger log = LoggerFactory.getLogger(GrpcWarmup.class);

    @GrpcClient("inventory")
    private InventoryServiceGrpc.InventoryServiceBlockingStub inventory;

    @EventListener(ApplicationReadyEvent.class)
    public void warmUp() {
        try {
            inventory.withDeadlineAfter(15, TimeUnit.SECONDS).getProduct(GetProductRequest.newBuilder().setProductId(1).build());
        } catch (StatusRuntimeException e) {
            // NOT_FOUND est normal : seul l'établissement de la connexion compte
        }
        log.info("Connexion gRPC vers inventory-service préchauffée");
    }
}
