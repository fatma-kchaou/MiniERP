package tn.minierp.gateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import static org.assertj.core.api.Assertions.assertThat;

/** Vérifie les règles d'accès par rôle appliquées par la gateway. */
class AccessRulesTest {

    @Test
    void seulAdminGereLesComptes() {
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/users", HttpMethod.GET, "ADMIN")).isTrue();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/users", HttpMethod.GET, "MANAGER")).isFalse();
    }

    @Test
    void caissierNePeutPasGererLesAchats() {
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/suppliers", HttpMethod.POST, "CASHIER")).isFalse();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/purchases/1/receive", HttpMethod.PATCH, "MANAGER")).isTrue();
    }

    @Test
    void caissierLitLeCatalogueEtVend() {
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/products", HttpMethod.GET, "CASHIER")).isTrue();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/products", HttpMethod.POST, "CASHIER")).isFalse();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/sales", HttpMethod.POST, "CASHIER")).isTrue();
    }

    @Test
    void iaReserveeAuxGestionnaires() {
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/analytics/ai/forecast", HttpMethod.GET, "MANAGER")).isTrue();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/analytics/ai/forecast", HttpMethod.GET, "CASHIER")).isFalse();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/analytics/ai/demo-data", HttpMethod.POST, "MANAGER")).isFalse();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/analytics/ai/demo-data", HttpMethod.POST, "ADMIN")).isTrue();
    }

    @Test
    void clientDeLaBoutiqueNAccedeQuASesCommandes() {
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/orders", HttpMethod.POST, "CUSTOMER")).isTrue();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/orders/me", HttpMethod.GET, "CUSTOMER")).isTrue();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/orders/4/cancel", HttpMethod.PATCH, "CUSTOMER")).isTrue();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/auth/me", HttpMethod.GET, "CUSTOMER")).isTrue();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/sales", HttpMethod.GET, "CUSTOMER")).isFalse();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/clients", HttpMethod.GET, "CUSTOMER")).isFalse();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/products", HttpMethod.GET, "CUSTOMER")).isFalse();
    }

    @Test
    void seulAdminModifieLesInformationsDeLEntreprise() {
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/company", HttpMethod.GET, "CASHIER")).isTrue();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/company", HttpMethod.PUT, "MANAGER")).isFalse();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/company", HttpMethod.PUT, "ADMIN")).isTrue();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/company", HttpMethod.GET, "CUSTOMER")).isFalse();
    }

    @Test
    void lesEmployesNePassentPasCommandeEnLigne() {
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/orders", HttpMethod.POST, "CASHIER")).isFalse();
        assertThat(JwtAuthenticationFilter.allowed("/api/v1/orders/me", HttpMethod.GET, "ADMIN")).isFalse();
    }
}
