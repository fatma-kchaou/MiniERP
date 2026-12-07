package tn.minierp.purchase.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tn.minierp.purchase.client.GrpcWarmup;
import tn.minierp.purchase.client.InventoryClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US-54 : même code, vraie base PostgreSQL 16 (Testcontainers) au lieu de H2.
 * Vérifie le schéma généré, les contraintes et les montants DECIMAL sur le moteur de production.
 * Ignoré automatiquement si Docker n'est pas disponible (il tourne dans la CI GitHub Actions).
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@AutoConfigureMockMvc
class PurchasePostgresContainerTest {

    @Container
    static final PostgreSQLContainer<?> DB = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("erp_purchase").withUsername("minierp").withPassword("test-only");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DB::getJdbcUrl);
        registry.add("spring.datasource.username", DB::getUsername);
        registry.add("spring.datasource.password", DB::getPassword);
    }

    @Autowired private MockMvc mvc;
    @Autowired private PurchaseRepository purchases;
    @MockBean private InventoryClient inventory;
    @MockBean private GrpcWarmup warmup;

    @Test
    void bonDeCommandeEnregistreDansPostgres() throws Exception {
        String supplier = mvc.perform(post("/api/v1/suppliers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Fournisseur PostgreSQL\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()
                .replaceAll(".*\"id\":(\\d+).*", "$1");
        mvc.perform(post("/api/v1/purchases").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"supplierId\":" + supplier + ",\"items\":[{\"productId\":1,\"quantity\":3,\"unitCost\":12.345}]}"))
                .andExpect(status().isCreated());

        assertThat(purchases.findAll()).singleElement()
                .satisfies(p -> assertThat(p.getTotalAmount()).isEqualByComparingTo("37.035"));
    }
}
