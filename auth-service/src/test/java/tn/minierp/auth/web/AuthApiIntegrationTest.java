package tn.minierp.auth.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tn.minierp.auth.domain.AppUser;
import tn.minierp.auth.repository.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US-09, US-10, US-61 : inscription d'un client (rôle CUSTOMER), connexion, refresh et erreurs (MockMvc, H2).
 * Clé JWT de test générée pour le test uniquement (aucun secret réel).
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:auth-api;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "JWT_SECRET=dGVzdC1rZXktcG91ci1sZXMtdGVzdHMtdW5pdGFpcmVzLW1pbmllcnAtMjAyNg==",
        "ADMIN_EMAIL=", "USER_EMAIL="
})
@AutoConfigureMockMvc
class AuthApiIntegrationTest {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;

    @Test
    void inscriptionCreeUnClientPuisConnexionEtRefresh() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(JSON)
                        .content("{\"email\":\"amira@test.tn\",\"password\":\"Client1234\",\"fullName\":\"Amira\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.password").doesNotExist());

        AppUser saved = users.findByEmailIgnoreCase("amira@test.tn").orElseThrow();
        assertThat(saved.getPassword()).startsWith("$2").isNotEqualTo("Client1234");   // BCrypt

        String body = mvc.perform(post("/api/v1/auth/login").contentType(JSON)
                        .content("{\"email\":\"amira@test.tn\",\"password\":\"Client1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andReturn().getResponse().getContentAsString();
        String refresh = body.replaceAll(".*\"refreshToken\":\"([^\"]+)\".*", "$1");

        mvc.perform(post("/api/v1/auth/refresh").contentType(JSON).content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void emailDejaUtiliseEtMauvaisMotDePasse() throws Exception {
        String req = "{\"email\":\"double@test.tn\",\"password\":\"Client1234\"}";
        mvc.perform(post("/api/v1/auth/register").contentType(JSON).content(req)).andExpect(status().isCreated());
        mvc.perform(post("/api/v1/auth/register").contentType(JSON).content(req)).andExpect(status().isConflict());
        mvc.perform(post("/api/v1/auth/login").contentType(JSON)
                        .content("{\"email\":\"double@test.tn\",\"password\":\"mauvais\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/register").contentType(JSON).content("{\"email\":\"pas-un-email\",\"password\":\"x\"}"))
                .andExpect(status().isBadRequest());
    }
}
