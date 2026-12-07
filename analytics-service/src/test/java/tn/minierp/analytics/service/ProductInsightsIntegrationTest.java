package tn.minierp.analytics.service;

import io.grpc.ManagedChannel;
import io.grpc.inprocess.InProcessChannelBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import tn.minierp.analytics.client.InventoryLookup;
import tn.minierp.analytics.grpc.v1.*;
import tn.minierp.analytics.repository.SaleLineRepository;
import tn.minierp.analytics.repository.SaleRecordRepository;
import tn.minierp.inventory.grpc.v1.ProductResponse;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US-75 / US-76 : les lignes de vente reçues par gRPC RecordSale alimentent les suggestions de
 * réapprovisionnement (stock lu dans inventory, ici simulé) et les recommandations « achetés ensemble ».
 */
@SpringBootTest(properties = {
        "grpc.server.in-process-name=insights-test",
        "spring.rabbitmq.listener.simple.auto-startup=false",   // pas de RabbitMQ réel dans ce test
        "grpc.server.port=-1",
        "spring.datasource.url=jdbc:h2:mem:analytics-insights;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class ProductInsightsIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private SaleRecordRepository records;
    @Autowired private SaleLineRepository lines;
    @MockBean private InventoryLookup inventory;

    private ManagedChannel channel;
    private AnalyticsServiceGrpc.AnalyticsServiceBlockingStub stub;

    @BeforeEach
    void setUp() {
        lines.deleteAll();
        records.deleteAll();
        channel = InProcessChannelBuilder.forName("insights-test").directExecutor().build();
        stub = AnalyticsServiceGrpc.newBlockingStub(channel);
        // 3 ventes : le clavier (1) est vendu avec la souris (2) deux fois, avec l'écran (3) une fois
        record(1, line(1, "Clavier", 10), line(2, "Souris", 2));
        record(2, line(1, "Clavier", 20), line(2, "Souris", 1));
        record(3, line(1, "Clavier", 30), line(3, "Écran", 1));
        when(inventory.product(anyLong())).thenReturn(Optional.empty());
        when(inventory.product(1L)).thenReturn(Optional.of(stock(1, "Clavier", 12, 5)));
        when(inventory.product(2L)).thenReturn(Optional.of(stock(2, "Souris", 100, 5)));
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        channel.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
    }

    @Test
    void recommandationsAcheteesEnsemble() throws Exception {
        RecommendResponse r = stub.recommendProducts(RecommendRequest.newBuilder().setProductId(1).build());
        assertThat(r.getProductsList()).extracting(Recommendation::getProductId).containsExactly(2L, 3L);
        assertThat(r.getProducts(0).getTimesBoughtTogether()).isEqualTo(2);

        mvc.perform(get("/api/v1/recommendations/1").param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.products", hasSize(1)))
                .andExpect(jsonPath("$.products[0].name").value("Souris"));
    }

    @Test
    void reapprovisionnementSuggereSelonLaVitesseDeVente() throws Exception {
        // Clavier : 60 vendus en 30 j = 2/jour ; stock 12 → 6 jours ; besoin = 2×14 + 5 − 12 = 21
        mvc.perform(get("/api/v1/analytics/ai/restock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions", hasSize(1)))   // la souris a assez de stock, l'écran n'existe plus
                .andExpect(jsonPath("$.suggestions[0].productId").value(1))
                .andExpect(jsonPath("$.suggestions[0].dailyVelocity").value(2.0))
                .andExpect(jsonPath("$.suggestions[0].daysLeft").value(6))
                .andExpect(jsonPath("$.suggestions[0].suggestedQuantity").value(21));

        RestockResponse g = stub.suggestRestock(RestockRequest.newBuilder().setCoverDays(7).build());
        assertThat(g.getSuggestions(0).getSuggestedQuantity()).isEqualTo(7);   // 2×7 + 5 − 12
        mvc.perform(get("/api/v1/analytics/ai/restock").param("historyDays", "2")).andExpect(status().isBadRequest());
    }

    private void record(long saleId, SaleLine... saleLines) {
        stub.recordSale(SaleRecord.newBuilder().setSaleId(saleId).setInvoiceNumber("FAC-" + saleId)
                .setTotalHt("10").setTotalTva("1.9").setTotalTtc("12.9").setSaleDate(Instant.now().toString())
                .addAllLines(java.util.List.of(saleLines)).build());
    }

    private static SaleLine line(long productId, String name, int qty) {
        return SaleLine.newBuilder().setProductId(productId).setProductName(name).setQuantity(qty).build();
    }

    private static ProductResponse stock(long id, String name, int stock, int min) {
        return ProductResponse.newBuilder().setProductId(id).setName(name).setStockQuantity(stock).setMinStockLevel(min)
                .setPrice("10").build();
    }
}
