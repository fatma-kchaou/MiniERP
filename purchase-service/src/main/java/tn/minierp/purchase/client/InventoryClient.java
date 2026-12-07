package tn.minierp.purchase.client;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tn.minierp.inventory.grpc.v1.AddStockRequest;
import tn.minierp.inventory.grpc.v1.InventoryServiceGrpc;
import tn.minierp.inventory.grpc.v1.StockLine;
import tn.minierp.purchase.exception.BusinessException;

import java.util.List;
import java.util.concurrent.TimeUnit;

/** Client gRPC vers inventory-service (port 9094) : ajoute le stock à la réception d'une commande. */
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

    public void addStock(String reference, List<Line> lines) {
        try {
            stub.withDeadlineAfter(deadlineMs, TimeUnit.MILLISECONDS).addStock(AddStockRequest.newBuilder()
                    .setPurchaseReference(reference)
                    .addAllLines(lines.stream().map(l -> StockLine.newBuilder()
                            .setProductId(l.productId()).setQuantity(l.quantity()).build()).toList())
                    .build());
            log.info("gRPC AddStock {} OK ({} ligne(s))", reference, lines.size());
        } catch (StatusRuntimeException e) {
            log.warn("gRPC AddStock {} refusé : {}", reference, e.getStatus());
            Status.Code code = e.getStatus().getCode();
            String detail = e.getStatus().getDescription();
            throw switch (code) {
                case NOT_FOUND -> new BusinessException(HttpStatus.NOT_FOUND, detail);
                case INVALID_ARGUMENT -> new BusinessException(HttpStatus.BAD_REQUEST, detail);
                case DEADLINE_EXCEEDED -> new BusinessException(HttpStatus.GATEWAY_TIMEOUT,
                        "inventory-service n'a pas répondu à temps (deadline dépassée)");
                case UNAVAILABLE -> new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                        "inventory-service est indisponible : la commande reste au statut COMMANDEE");
                default -> new BusinessException(HttpStatus.BAD_GATEWAY, "inventory-service : " + code + " " + detail);
            };
        }
    }
}
