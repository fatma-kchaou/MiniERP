package tn.minierp.inventory.grpc;

import io.grpc.Status;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tn.minierp.inventory.domain.Product;
import tn.minierp.inventory.grpc.v1.*;
import tn.minierp.inventory.service.StockService;

import java.util.List;
import java.util.Map;

/**
 * Serveur gRPC d'inventory-service (port 9094), implémentation du contrat inventory.proto.
 * - ReserveStock, AddStock, GetProduct : RPC unaires
 * - WatchLowStock : RPC en streaming serveur
 */
@GrpcService
public class InventoryGrpcService extends InventoryServiceGrpc.InventoryServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(InventoryGrpcService.class);

    private final StockService stock;
    private final LowStockNotifier notifier;

    public InventoryGrpcService(StockService stock, LowStockNotifier notifier) {
        this.stock = stock;
        this.notifier = notifier;
    }

    @Override
    public void reserveStock(ReserveStockRequest req, StreamObserver<ReserveStockResponse> out) {
        try {
            List<Product> updated = stock.reserve(toMap(req.getLinesList()));
            log.info("ReserveStock {} : {} produit(s) mis à jour", req.getSaleReference(), updated.size());
            out.onNext(ReserveStockResponse.newBuilder().setReserved(true)
                    .addAllProducts(updated.stream().map(InventoryGrpcService::toStock).toList()).build());
            out.onCompleted();
            notifier.publish(updated);   // après la validation de la transaction
        } catch (StockException e) {
            log.warn("ReserveStock {} refusé : {}", req.getSaleReference(), e.getMessage());
            out.onError(e.toStatus().asRuntimeException());
        } catch (RuntimeException e) {
            log.error("ReserveStock {} : erreur interne", req.getSaleReference(), e);
            out.onError(Status.INTERNAL.withDescription("Erreur interne du service de stock").asRuntimeException());
        }
    }

    @Override
    public void addStock(AddStockRequest req, StreamObserver<StockResponse> out) {
        try {
            List<Product> updated = stock.add(toMap(req.getLinesList()));
            log.info("AddStock {} : {} produit(s) mis à jour", req.getPurchaseReference(), updated.size());
            // Le contrat renvoie un StockResponse : celui du premier produit (le cas courant est une seule ligne)
            out.onNext(toStock(updated.get(0)));
            out.onCompleted();
        } catch (StockException e) {
            out.onError(e.toStatus().asRuntimeException());
        } catch (RuntimeException e) {
            log.error("AddStock {} : erreur interne", req.getPurchaseReference(), e);
            out.onError(Status.INTERNAL.withDescription("Erreur interne du service de stock").asRuntimeException());
        }
    }

    @Override
    public void getProduct(GetProductRequest req, StreamObserver<ProductResponse> out) {
        try {
            Product p = stock.get(req.getProductId());
            out.onNext(ProductResponse.newBuilder()
                    .setProductId(p.getId())
                    .setSku(p.getSku())
                    .setName(p.getName())
                    .setPrice(p.getPrice().toPlainString())
                    .setStockQuantity(p.getStockQuantity())
                    .setMinStockLevel(p.getMinStockLevel())
                    .build());
            out.onCompleted();
        } catch (StockException e) {
            out.onError(e.toStatus().asRuntimeException());
        }
    }

    /** Flux continu : envoie d'abord les produits déjà en stock bas, puis une alerte à chaque nouveau passage sous le seuil. */
    @Override
    public void watchLowStock(WatchLowStockRequest req, StreamObserver<LowStockAlert> out) {
        ServerCallStreamObserver<LowStockAlert> stream = (ServerCallStreamObserver<LowStockAlert>) out;
        long categoryId = req.getCategoryId();
        for (Product p : stock.lowStock(categoryId == 0 ? null : categoryId)) {
            stream.onNext(LowStockNotifier.toAlert(p));
        }
        notifier.subscribe(stream, categoryId);   // le flux reste ouvert
    }

    private static Map<Long, Integer> toMap(List<StockLine> lines) {
        return StockService.merge(lines.stream().map(l -> new long[]{l.getProductId(), l.getQuantity()}).toList());
    }

    private static StockResponse toStock(Product p) {
        return StockResponse.newBuilder()
                .setProductId(p.getId())
                .setName(p.getName())
                .setStockQuantity(p.getStockQuantity())
                .setLowStock(p.isLowStock())
                .build();
    }
}
