package tn.minierp.sales.client;

import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.minierp.inventory.grpc.v1.*;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Client gRPC vers inventory-service (port 9094), généré depuis inventory.proto.
 * Chaque appel a une DEADLINE : au-delà, gRPC abandonne avec DEADLINE_EXCEEDED.
 */
@Component
public class InventoryClient {

    private static final Logger log = LoggerFactory.getLogger(InventoryClient.class);

    public record Line(long productId, int quantity) {
    }

    @GrpcClient("inventory")
    private InventoryServiceGrpc.InventoryServiceBlockingStub stub;

    private final long deadlineMs;

    public InventoryClient(@Value("${INVENTORY_GRPC_DEADLINE_MS:2000}") long deadlineMs) {
        this.deadlineMs = deadlineMs;
    }

    public ProductResponse getProduct(long productId) {
        try {
            return stub().getProduct(GetProductRequest.newBuilder().setProductId(productId).build());
        } catch (StatusRuntimeException e) {
            throw RemoteServiceException.from(e, "inventory-service");
        }
    }

    /** Retire le stock d'une vente. Tout ou rien : si un produit manque, rien n'est retiré. */
    public ReserveStockResponse reserve(String reference, List<Line> lines) {
        try {
            ReserveStockResponse r = stub().reserveStock(ReserveStockRequest.newBuilder()
                    .setSaleReference(reference).addAllLines(toProto(lines)).build());
            log.info("gRPC ReserveStock {} OK", reference);
            return r;
        } catch (StatusRuntimeException e) {
            log.warn("gRPC ReserveStock {} refusé : {}", reference, e.getStatus());
            throw RemoteServiceException.from(e, "inventory-service");
        }
    }

    /** Remet du stock (annulation d'une vente, ou compensation si l'enregistrement de la vente échoue). */
    public void add(String reference, List<Line> lines) {
        try {
            stub().addStock(AddStockRequest.newBuilder().setPurchaseReference(reference).addAllLines(toProto(lines)).build());
            log.info("gRPC AddStock {} OK", reference);
        } catch (StatusRuntimeException e) {
            throw RemoteServiceException.from(e, "inventory-service");
        }
    }

    private InventoryServiceGrpc.InventoryServiceBlockingStub stub() {
        return stub.withDeadlineAfter(deadlineMs, TimeUnit.MILLISECONDS);
    }

    private static List<StockLine> toProto(List<Line> lines) {
        return lines.stream().map(l -> StockLine.newBuilder().setProductId(l.productId()).setQuantity(l.quantity()).build())
                .toList();
    }
}
