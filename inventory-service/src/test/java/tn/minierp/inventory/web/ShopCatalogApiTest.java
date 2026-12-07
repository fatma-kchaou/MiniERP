package tn.minierp.inventory.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US-62 : catalogue public de la boutique (MockMvc, H2, catalogue de démonstration créé au démarrage).
 * Vérifie la pagination, la recherche, le filtre, le prix TTC et que le stock exact n'est jamais exposé.
 */
@SpringBootTest(properties = {
        "grpc.server.in-process-name=inventory-shop-test",
        "grpc.server.port=-1",
        "spring.datasource.url=jdbc:h2:mem:inventory-shop;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "SHOP_DEMO_CATALOG=true"
})
@AutoConfigureMockMvc
class ShopCatalogApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void paginationEtStockMasque() throws Exception {
        mvc.perform(get("/api/v1/catalog/products").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(5)))
                .andExpect(jsonPath("$.totalItems").value(18))
                .andExpect(jsonPath("$.totalPages").value(4))
                .andExpect(jsonPath("$.items[0].stockQuantity").doesNotExist())
                .andExpect(jsonPath("$.items[0].costPrice").doesNotExist())
                .andExpect(jsonPath("$.items[0].available").isBoolean());
    }

    @Test
    void rechercheTriEtPrixTtc() throws Exception {
        mvc.perform(get("/api/v1/catalog/products").param("q", "casque"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].priceHt").value(259.0))
                .andExpect(jsonPath("$.items[0].priceTtc").value(308.21));   // 259 × 1,19
        mvc.perform(get("/api/v1/catalog/products").param("sort", "priceDesc").param("size", "1"))
                .andExpect(jsonPath("$.items[0].name").value(containsString("iPhone")));
    }

    @Test
    void ruptureDeStockEtProduitIntrouvable() throws Exception {
        mvc.perform(get("/api/v1/catalog/products").param("q", "souris ergonomique"))
                .andExpect(jsonPath("$.items[0].available").value(false));
        mvc.perform(get("/api/v1/catalog/products/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/catalog/categories"))
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[*].productCount", everyItem(greaterThan(0))));
    }
}
