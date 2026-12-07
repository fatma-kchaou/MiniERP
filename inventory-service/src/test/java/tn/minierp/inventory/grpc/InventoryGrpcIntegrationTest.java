package tn.minierp.inventory.grpc;

import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tn.minierp.inventory.domain.Product;
import tn.minierp.inventory.grpc.v1.*;
import tn.minierp.inventory.repository.ProductRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * US-51 : test d'intégration gRPC d'inventory-service. Le vrai serveur gRPC (grpc-spring) tourne « in-process »
 * (sans réseau) sur une base H2 en mémoire ; on l'appelle avec les stubs générés depuis inventory.proto.
 */
@SpringBootTest(properties = {
        "grpc.server.in-process-name=inventory-test",
        "grpc.server.port=-1",
        "spring.datasource.url=jdbc:h2:mem:inventory-grpc;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "SHOP_DEMO_CATALOG=false"
})
class InventoryGrpcIntegrationTest {

    @Autowired
    private ProductRepository products;

    private ManagedChannel channel;
    private InventoryServiceGrpc.InventoryServiceBlockingStub blocking;
    private InventoryServiceGrpc.InventoryServiceStub async;
    private long keyboard;
    private long mouse;

    @BeforeEach
    void setUp() {
        products.deleteAll();
        keyboard = products.save(product("KB-1", "Clavier", 10, 2)).getId();
        mouse = products.save(product("MS-1", "Souris", 1, 3)).getId();   // déjà sous le seuil
        channel = InProcessChannelBuilder.forName("inventory-test").directExecutor().build();
        blocking = InventoryServiceGrpc.newBlockingStub(channel);
        async = InventoryServiceGrpc.newStub(channel);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        channel.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
    }

    @Test
    void getProductRenvoieLeProduitOuNotFound() {
        ProductResponse p = blocking.getProduct(GetProductRequest.newBuilder().setProductId(keyboard).build());
        assertThat(p.getName()).isEqualTo("Clavier");
        assertThat(p.getStockQuantity()).isEqualTo(10);

        assertThatThrownBy(() -> blocking.getProduct(GetProductRequest.newBuilder().setProductId(999_999).build()))
                .isInstanceOf(StatusRuntimeException.class)
                .extracting(e -> ((StatusRuntimeException) e).getStatus().getCode())
                .isEqualTo(Status.Code.NOT_FOUND);
    }

    @Test
    void reserveStockDecrementeLeStock() {
        ReserveStockResponse r = blocking.reserveStock(reserve("VENTE-1", keyboard, 4));
        assertThat(r.getReserved()).isTrue();
        assertThat(products.findById(keyboard).orElseThrow().getStockQuantity()).isEqualTo(6);
    }

    @Test
    void reserveStockRefuseSiStockInsuffisantSansRienModifier() {
        assertThatThrownBy(() -> blocking.reserveStock(ReserveStockRequest.newBuilder().setSaleReference("VENTE-2")
                .addLines(line(keyboard, 2)).addLines(line(mouse, 5)).build()))
                .isInstanceOf(StatusRuntimeException.class)
                .extracting(e -> ((StatusRuntimeException) e).getStatus().getCode())
                .isEqualTo(Status.Code.FAILED_PRECONDITION);
        // tout ou rien : la ligne « clavier » n'a pas été retirée
        assertThat(products.findById(keyboard).orElseThrow().getStockQuantity()).isEqualTo(10);
    }

    @Test
    void addStockAjouteEtRefuseLesQuantitesInvalides() {
        StockResponse s = blocking.addStock(AddStockRequest.newBuilder().setPurchaseReference("BC-1")
                .addLines(line(mouse, 7)).build());
        assertThat(s.getStockQuantity()).isEqualTo(8);

        assertThatThrownBy(() -> blocking.addStock(AddStockRequest.newBuilder().setPurchaseReference("BC-2")
                .addLines(line(mouse, 0)).build()))
                .isInstanceOf(StatusRuntimeException.class)
                .extracting(e -> ((StatusRuntimeException) e).getStatus().getCode())
                .isEqualTo(Status.Code.INVALID_ARGUMENT);
    }

    @Test
    void watchLowStockEnvoieLesAlertesExistantesPuisLesNouvelles() throws InterruptedException {
        List<LowStockAlert> alerts = new CopyOnWriteArrayList<>();
        CountDownLatch first = new CountDownLatch(1);
        CountDownLatch two = new CountDownLatch(2);
        async.watchLowStock(WatchLowStockRequest.getDefaultInstance(), new StreamObserver<>() {
            public void onNext(LowStockAlert a) { alerts.add(a); first.countDown(); two.countDown(); }
            public void onError(Throwable t) { }
            public void onCompleted() { }
        });
        // 1re alerte immédiate : la souris est déjà sous son seuil
        assertThat(first.await(3, TimeUnit.SECONDS)).isTrue();
        Thread.sleep(200);   // laisse le serveur enregistrer l'abonnement après l'envoi de l'état initial
        // 2e alerte poussée en direct : le clavier passe sous son seuil (10 - 9 = 1 <= 2)
        blocking.reserveStock(reserve("VENTE-3", keyboard, 9));

        assertThat(two.await(3, TimeUnit.SECONDS)).isTrue();
        assertThat(alerts).extracting(LowStockAlert::getSku).containsExactly("MS-1", "KB-1");
        assertThat(alerts.get(1).getStockQuantity()).isEqualTo(1);
    }

    private static ReserveStockRequest reserve(String ref, long productId, int qty) {
        return ReserveStockRequest.newBuilder().setSaleReference(ref).addLines(line(productId, qty)).build();
    }

    private static StockLine line(long productId, int qty) {
        return StockLine.newBuilder().setProductId(productId).setQuantity(qty).build();
    }

    private static Product product(String sku, String name, int stock, int min) {
        Product p = new Product();
        p.setSku(sku);
        p.setName(name);
        p.setPrice(new BigDecimal("10.000"));
        p.setStockQuantity(stock);
        p.setMinStockLevel(min);
        return p;
    }
}
