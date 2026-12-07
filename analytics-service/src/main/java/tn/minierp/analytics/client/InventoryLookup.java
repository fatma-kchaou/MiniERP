package tn.minierp.analytics.client;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tn.minierp.analytics.exception.BusinessException;
import tn.minierp.inventory.grpc.v1.GetProductRequest;
import tn.minierp.inventory.grpc.v1.InventoryServiceGrpc;
import tn.minierp.inventory.grpc.v1.ProductResponse;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/** Stock actuel d'un produit, lu dans inventory-service par gRPC GetProduct (US-75). */
@Component
public class InventoryLookup {

    @GrpcClient("inventory")
    private InventoryServiceGrpc.InventoryServiceBlockingStub stub;

    private final long deadlineMs;

    public InventoryLookup(@Value("${INVENTORY_GRPC_DEADLINE_MS:2000}") long deadlineMs) {
        this.deadlineMs = deadlineMs;
    }

    /** Vide si le produit n'existe plus ; 503 si inventory-service ne répond pas. */
    public Optional<ProductResponse> product(long productId) {
        try {
            return Optional.of(stub.withDeadlineAfter(deadlineMs, TimeUnit.MILLISECONDS)
                    .getProduct(GetProductRequest.newBuilder().setProductId(productId).build()));
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                return Optional.empty();
            }
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                    "inventory-service indisponible (" + e.getStatus().getCode() + ") : stock impossible à lire");
        }
    }
}
