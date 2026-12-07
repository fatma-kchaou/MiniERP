package tn.minierp.analytics.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI(@Value("${GATEWAY_PUBLIC_URL:http://localhost:8090}") String gatewayUrl,
                           @Value("${server.port}") String port) {
        return new OpenAPI()
                // Bouton « Authorize » : coller l'accessToken obtenu par POST /api/v1/auth/login
                .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .info(new Info()
                        .title("MiniERP - analytics-service")
                        .version("v1")
                        .description("Statistiques de ventes et IA : prévision du chiffre d'affaires, détection d'anomalies, synthèse")
                        .contact(new Contact().name("MiniERP Cloud - mini-projet SOA 2026")))
                .servers(List.of(
                        new Server().url(gatewayUrl).description("Via l'API Gateway (JWT requis)"),
                        new Server().url("http://localhost:" + port).description("Service en direct (développement)")));
    }
}
