package tn.minierp.purchase.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tn.minierp.purchase.client.GrpcWarmup;
import tn.minierp.purchase.client.InventoryClient;
import tn.minierp.purchase.exception.BusinessException;
import tn.minierp.purchase.repository.PurchaseRepository;
import tn.minierp.purchase.repository.SupplierRepository;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US-50 : test d'intégration REST (MockMvc) de purchase-service sur H2 :
 * fournisseurs, bon de commande, réception (appel gRPC AddStock simulé) et cas d'erreur.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:purchase-api;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class PurchaseApiIntegrationTest {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    @Autowired private MockMvc mvc;
    @Autowired private PurchaseRepository purchases;
    @Autowired private SupplierRepository suppliers;

    @MockBean private InventoryClient inventory;
    @MockBean private GrpcWarmup warmup;

    @BeforeEach
    void setUp() {
        purchases.deleteAll();
        suppliers.deleteAll();
    }

    @Test
    void bonDeCommandePuisReceptionMetAJourLeStock() throws Exception {
        long supplier = createSupplier();
        String id = mvc.perform(post("/api/v1/purchases").contentType(JSON).header("X-User-Email", "gerant@minierp.tn")
                        .content("{\"supplierId\":" + supplier + ",\"items\":[{\"productId\":1,\"productName\":\"Clavier\","
                                + "\"quantity\":20,\"unitCost\":30.000}]}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("COMMANDEE"))
                .andExpect(jsonPath("$.totalAmount").value(600.0))
                .andReturn().getResponse().getContentAsString().replaceAll(".*\"id\":(\\d+).*", "$1");

        mvc.perform(patch("/api/v1/purchases/" + id + "/receive"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECUE"))
                .andExpect(jsonPath("$.receivedDate").exists());
        verify(inventory).addStock(anyString(), anyList());

        // une commande déjà reçue ne peut pas l'être une 2e fois
        mvc.perform(patch("/api/v1/purchases/" + id + "/receive")).andExpect(status().isConflict());
    }

    @Test
    void siInventoryEstIndisponibleLaCommandeResteCommandee() throws Exception {
        long supplier = createSupplier();
        String id = mvc.perform(post("/api/v1/purchases").contentType(JSON)
                        .content("{\"supplierId\":" + supplier + ",\"items\":[{\"productId\":1,\"quantity\":5,\"unitCost\":10}]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString().replaceAll(".*\"id\":(\\d+).*", "$1");
        doThrow(new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "inventory-service est indisponible"))
                .when(inventory).addStock(anyString(), anyList());

        mvc.perform(patch("/api/v1/purchases/" + id + "/receive")).andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/v1/purchases/" + id)).andExpect(jsonPath("$.status").value("COMMANDEE"));
    }

    @Test
    void erreursDeValidationEtRessourcesIntrouvables() throws Exception {
        mvc.perform(post("/api/v1/suppliers").contentType(JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
        mvc.perform(post("/api/v1/purchases").contentType(JSON).content("{\"supplierId\":999999,\"items\":["
                        + "{\"productId\":1,\"quantity\":1,\"unitCost\":1}]}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/purchases/999999")).andExpect(status().isNotFound());
    }

    private long createSupplier() throws Exception {
        String body = mvc.perform(post("/api/v1/suppliers").contentType(JSON)
                        .content("{\"name\":\"TechDistrib SA\",\"email\":\"ventes@techdistrib.tn\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }
}
