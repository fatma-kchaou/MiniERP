package tn.minierp.sales.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tn.minierp.inventory.grpc.v1.ProductResponse;
import tn.minierp.inventory.grpc.v1.ReserveStockResponse;
import tn.minierp.sales.client.AnalyticsClient;
import tn.minierp.sales.client.EinvoiceClient;
import tn.minierp.sales.client.GrpcWarmup;
import tn.minierp.sales.client.InventoryClient;
import tn.minierp.sales.domain.FiscalStatus;
import tn.minierp.sales.exception.BusinessException;
import tn.minierp.sales.repository.ClientRepository;
import tn.minierp.sales.repository.SaleRepository;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US-50 et US-72 : tests d'intégration REST (MockMvc) de sales-service sur une base H2.
 * Les appels sortants (gRPC inventory / analytics, SOAP einvoice) sont simulés : on teste ici
 * les contrôleurs, la validation, les codes HTTP, les calculs et le parcours de commande en ligne.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:sales-api;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class SalesApiIntegrationTest {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    @Autowired private MockMvc mvc;
    @Autowired private SaleRepository sales;
    @Autowired private ClientRepository clients;

    @MockBean private InventoryClient inventory;
    @MockBean private AnalyticsClient analytics;
    @MockBean private EinvoiceClient einvoice;
    @MockBean private GrpcWarmup warmup;
    @MockBean private tn.minierp.sales.event.SaleEventPublisher events;   // pas de RabbitMQ réel dans ce test

    @BeforeEach
    void setUp() {
        sales.deleteAll();
        clients.deleteAll();
        when(inventory.getProduct(1L)).thenReturn(product(1, "Clavier USB", "45.500"));
        when(inventory.getProduct(2L)).thenReturn(product(2, "Souris", "9.000"));
        when(inventory.reserve(anyString(), anyList())).thenReturn(ReserveStockResponse.newBuilder().setReserved(true).build());
        when(analytics.recordSale(any())).thenReturn(true);
        when(einvoice.declare(any())).thenReturn(new EinvoiceClient.Result(FiscalStatus.DECLAREE, "DECL-2026-000001", "ok"));
    }

    // ---------------------------------------------------------------- clients (US-12)

    @Test
    void crudClientAvecLesBonsCodesHttp() throws Exception {
        String location = mvc.perform(post("/api/v1/clients").contentType(JSON)
                        .content("{\"name\":\"Société Carthage\",\"email\":\"contact@carthage.tn\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.name").value("Société Carthage"))
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get(location)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value("contact@carthage.tn"));
        mvc.perform(get("/api/v1/clients/999999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404)).andExpect(jsonPath("$.path").value("/api/v1/clients/999999"));
        mvc.perform(delete(location)).andExpect(status().isNoContent());
    }

    @Test
    void validationDonne400AvecLeDetailParChamp() throws Exception {
        mvc.perform(post("/api/v1/clients").contentType(JSON).content("{\"name\":\"\",\"email\":\"pas-un-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    // ---------------------------------------------------------------- ventes caisse (US-13, US-30 à US-33)

    @Test
    void venteCaisseCalculeLesTotauxEtAppelleLesServices() throws Exception {
        long clientId = clients.save(client("Client caisse", null)).getId();
        mvc.perform(post("/api/v1/sales").contentType(JSON).header("X-User-Email", "caisse@minierp.tn")
                        .content("{\"clientId\":" + clientId + ",\"items\":[{\"productId\":1,\"quantity\":2},"
                                + "{\"productId\":2,\"quantity\":1}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalHt").value(100.0))
                .andExpect(jsonPath("$.totalTva").value(19.0))
                .andExpect(jsonPath("$.stampDuty").value(1.0))
                .andExpect(jsonPath("$.totalTtc").value(120.0))
                .andExpect(jsonPath("$.invoiceNumber").value(org.hamcrest.Matchers.startsWith("FAC-")))
                .andExpect(jsonPath("$.fiscalStatus").value("DECLAREE"))
                .andExpect(jsonPath("$.channel").value("POS"));
        verify(inventory).reserve(org.mockito.ArgumentMatchers.startsWith("VENTE-"), anyList());
        verify(analytics).recordSale(any());
        verify(einvoice).declare(any());
    }

    // ---------------------------------------------------------------- boutique en ligne (US-64, 65, 71, 72)

    @Test
    void parcoursClientCommandeHistoriqueEtAnnulation() throws Exception {
        String order = "{\"fullName\":\"Amira Ben Salah\",\"phone\":\"+216 20 000 000\",\"address\":\"Sfax\","
                + "\"items\":[{\"productId\":1,\"quantity\":2}]}";
        String id = mvc.perform(post("/api/v1/orders").contentType(JSON).header("X-User-Email", "amira@test.tn").content(order))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMEE"))
                .andExpect(jsonPath("$.items[0].productName").value("Clavier USB"))
                .andExpect(jsonPath("$.totalTtc").value(109.29))   // 91 HT + 17,29 TVA + 1 timbre
                .andReturn().getResponse().getContentAsString().replaceAll(".*\"id\":(\\d+).*", "$1");

        // l'historique ne contient que les commandes du client
        mvc.perform(get("/api/v1/orders/me").header("X-User-Email", "amira@test.tn"))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/v1/orders/me").header("X-User-Email", "autre@test.tn"))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        // un autre client ne peut ni voir ni annuler la commande : 404
        mvc.perform(get("/api/v1/orders/" + id).header("X-User-Email", "autre@test.tn")).andExpect(status().isNotFound());
        mvc.perform(patch("/api/v1/orders/" + id + "/cancel").header("X-User-Email", "autre@test.tn"))
                .andExpect(status().isNotFound());

        // annulation : stock rendu par gRPC AddStock, puis 409 si on recommence
        mvc.perform(patch("/api/v1/orders/" + id + "/cancel").header("X-User-Email", "amira@test.tn"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ANNULEE"));
        verify(inventory).add(org.mockito.ArgumentMatchers.startsWith("ANNULATION-"), anyList());
        verify(analytics).recordCancellation(any());
        mvc.perform(patch("/api/v1/orders/" + id + "/cancel").header("X-User-Email", "amira@test.tn"))
                .andExpect(status().isConflict());
    }

    @Test
    void prixImposeParLeCatalogueEtNonParLeNavigateur() throws Exception {
        mvc.perform(post("/api/v1/orders").contentType(JSON).header("X-User-Email", "malin@test.tn")
                        .content("{\"fullName\":\"X\",\"phone\":\"1\",\"address\":\"S\","
                                + "\"items\":[{\"productId\":2,\"quantity\":1,\"unitPrice\":0.001}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].unitPriceHt").value(9.0));
    }

    @Test
    void stockInsuffisantDonne409SansReveleLeStockExact() throws Exception {
        when(inventory.reserve(anyString(), anyList())).thenThrow(new BusinessException(HttpStatus.CONFLICT,
                "Stock insuffisant pour Clavier USB (KB-1) : disponible 1, demandé 5"));
        mvc.perform(post("/api/v1/orders").contentType(JSON).header("X-User-Email", "amira@test.tn")
                        .content("{\"fullName\":\"A\",\"phone\":\"1\",\"address\":\"S\",\"items\":[{\"productId\":1,\"quantity\":5}]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("Clavier USB")))
                .andExpect(jsonPath("$.message").value(not(containsString("disponible 1"))));
    }

    @Test
    void commandeSansIdentiteOuInvalide() throws Exception {
        String order = "{\"fullName\":\"A\",\"phone\":\"1\",\"address\":\"S\",\"items\":[{\"productId\":1,\"quantity\":1}]}";
        mvc.perform(post("/api/v1/orders").contentType(JSON).content(order)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/orders").contentType(JSON).header("X-User-Email", "a@test.tn")
                        .content("{\"fullName\":\"A\",\"phone\":\"1\",\"address\":\"S\",\"items\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void informationsEntrepriseEnBaseEtModifiables() throws Exception {
        mvc.perform(get("/api/v1/company"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fiscalNumber").isNotEmpty());
        mvc.perform(put("/api/v1/company").contentType(JSON).header("X-User-Email", "admin@minierp.tn")
                        .content("{\"name\":\"Société Test\",\"fiscalNumber\":\"7654321B/A/000\",\"phone\":\"+216 74 111 222\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedBy").value("admin@minierp.tn"));
        mvc.perform(get("/api/v1/company")).andExpect(jsonPath("$.name").value("Société Test"));
        // un matricule mal formé ferait refuser toutes les déclarations : il est rejeté dès la saisie
        mvc.perform(put("/api/v1/company").contentType(JSON).content("{\"name\":\"X\",\"fiscalNumber\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.fiscalNumber").exists());
    }

    private static ProductResponse product(long id, String name, String price) {
        return ProductResponse.newBuilder().setProductId(id).setName(name).setPrice(price).setStockQuantity(50).build();
    }

    private static tn.minierp.sales.domain.Client client(String name, String email) {
        tn.minierp.sales.domain.Client c = new tn.minierp.sales.domain.Client();
        c.setName(name);
        c.setEmail(email);
        return c;
    }
}
