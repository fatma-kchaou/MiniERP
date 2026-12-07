package tn.minierp.analytics.grpc;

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
import tn.minierp.analytics.grpc.v1.*;
import tn.minierp.analytics.repository.SaleRecordRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * US-51 : test d'intégration gRPC d'analytics-service (serveur grpc-spring « in-process », base H2) :
 * RecordSale, GetSalesReport et le flux StreamDailySales mis à jour en direct.
 */
@SpringBootTest(properties = {
        "grpc.server.in-process-name=analytics-test",
        "spring.rabbitmq.listener.simple.auto-startup=false",   // pas de RabbitMQ réel dans ce test
        "grpc.server.port=-1",
        "spring.datasource.url=jdbc:h2:mem:analytics-grpc;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AnalyticsGrpcIntegrationTest {

    @Autowired
    private SaleRecordRepository records;

    private ManagedChannel channel;
    private AnalyticsServiceGrpc.AnalyticsServiceBlockingStub blocking;
    private AnalyticsServiceGrpc.AnalyticsServiceStub async;

    @BeforeEach
    void setUp() {
        records.deleteAll();
        channel = InProcessChannelBuilder.forName("analytics-test").directExecutor().build();
        blocking = AnalyticsServiceGrpc.newBlockingStub(channel);
        async = AnalyticsServiceGrpc.newStub(channel);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        channel.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
    }

    @Test
    void recordSalePuisRapportDuJour() {
        assertThat(blocking.recordSale(sale(1, "100.000", "19.000", "120.000")).getRecorded()).isTrue();
        assertThat(blocking.recordSale(sale(2, "50.000", "9.500", "60.500")).getRecorded()).isTrue();

        SalesReport r = blocking.getSalesReport(ReportRequest.getDefaultInstance());
        assertThat(r.getSalesCount()).isEqualTo(2);
        assertThat(new BigDecimal(r.getRevenueHt())).isEqualByComparingTo("150");
        assertThat(new BigDecimal(r.getVatCollected())).isEqualByComparingTo("28.5");
        assertThat(new BigDecimal(r.getRevenueTtc())).isEqualByComparingTo("180.5");
    }

    @Test
    void venteAnnuleeRetireeDuRapport() {
        blocking.recordSale(sale(5, "100.000", "19.000", "120.000"));
        blocking.recordSale(SaleRecord.newBuilder().setSaleId(5).setInvoiceNumber("FAC-5").setCancelled(true).build());
        assertThat(blocking.getSalesReport(ReportRequest.getDefaultInstance()).getSalesCount()).isZero();
    }

    @Test
    void recordSaleRefuseLesDonneesIncompletes() {
        assertThatThrownBy(() -> blocking.recordSale(SaleRecord.newBuilder().setInvoiceNumber("FAC-X").build()))
                .isInstanceOf(StatusRuntimeException.class)
                .extracting(e -> ((StatusRuntimeException) e).getStatus().getCode())
                .isEqualTo(Status.Code.INVALID_ARGUMENT);
    }

    @Test
    void rapportRefuseUnePeriodeInversee() {
        assertThatThrownBy(() -> blocking.getSalesReport(ReportRequest.newBuilder()
                .setFromDate("2026-11-30").setToDate("2026-11-01").build()))
                .isInstanceOf(StatusRuntimeException.class)
                .extracting(e -> ((StatusRuntimeException) e).getStatus().getCode())
                .isEqualTo(Status.Code.INVALID_ARGUMENT);
    }

    @Test
    void streamDailySalesPousseUnNouveauTotalApresChaqueVente() throws InterruptedException {
        List<DailySales> totals = new CopyOnWriteArrayList<>();
        CountDownLatch first = new CountDownLatch(1);
        CountDownLatch two = new CountDownLatch(2);
        async.streamDailySales(DailySalesRequest.getDefaultInstance(), new StreamObserver<>() {
            public void onNext(DailySales d) { totals.add(d); first.countDown(); two.countDown(); }
            public void onError(Throwable t) { }
            public void onCompleted() { }
        });
        assertThat(first.await(3, TimeUnit.SECONDS)).isTrue();          // total initial du jour
        Thread.sleep(200);                                              // abonnement enregistré côté serveur
        blocking.recordSale(sale(10, "200.000", "38.000", "239.000"));  // nouvelle vente → nouveau total poussé

        assertThat(two.await(3, TimeUnit.SECONDS)).isTrue();
        assertThat(totals.get(0).getSalesCount()).isZero();
        assertThat(totals.get(1).getSalesCount()).isEqualTo(1);
        assertThat(new BigDecimal(totals.get(1).getRevenueTtc())).isEqualByComparingTo("239");
    }

    private static SaleRecord sale(long id, String ht, String tva, String ttc) {
        return SaleRecord.newBuilder().setSaleId(id).setInvoiceNumber("FAC-" + id)
                .setTotalHt(ht).setTotalTva(tva).setTotalTtc(ttc).setSaleDate(Instant.now().toString()).build();
    }
}
