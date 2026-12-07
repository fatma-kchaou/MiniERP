package tn.minierp.einvoice.endpoint;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.ws.test.server.MockWebServiceClient;

import javax.xml.transform.Source;
import java.util.Map;

import static org.springframework.ws.test.server.RequestCreators.withPayload;
import static org.springframework.ws.test.server.ResponseMatchers.*;

/**
 * US-52 : test d'intégration SOAP d'einvoice-service avec MockWebServiceClient
 * (vrai endpoint, vraie validation métier, base H2) — cas nominal et SOAP Fault.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:einvoice-soap;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class EinvoiceSoapIntegrationTest {

    private static final String NS = "http://minierp.tn/einvoice";
    private static final Map<String, String> NAMESPACES = Map.of("e", NS);

    @Autowired
    private ApplicationContext context;

    private MockWebServiceClient client;

    @BeforeEach
    void setUp() {
        client = MockWebServiceClient.createClient(context);
    }

    @Test
    void declarerFactureRenvoieUnNumeroDeDeclaration() {
        client.sendRequest(withPayload(declaration("1234567A/M/A/000", "FAC-TEST-0001", "100.000")))
                .andExpect(noFault())
                .andExpect(xpath("//e:numeroDeclaration", NAMESPACES).exists())
                .andExpect(xpath("//e:statut", NAMESPACES).evaluatesTo("ACCEPTEE"));
    }

    @Test
    void calculerTaxesAppliqueTvaEtTimbre() {
        client.sendRequest(withPayload(xml("<e:CalculerTaxesRequest xmlns:e=\"" + NS + "\">"
                        + "<e:montantHT>100.000</e:montantHT></e:CalculerTaxesRequest>")))
                .andExpect(noFault())
                .andExpect(xpath("//e:montantTVA", NAMESPACES).evaluatesTo(19.0))
                .andExpect(xpath("//e:timbreFiscal", NAMESPACES).evaluatesTo(1.0))
                .andExpect(xpath("//e:montantTTC", NAMESPACES).evaluatesTo(120.0));
    }

    @Test
    void matriculeInvalideDonneUnSoapFaultClient() {
        client.sendRequest(withPayload(declaration("123", "FAC-TEST-0002", "100.000")))
                .andExpect(clientOrSenderFault());
    }

    @Test
    void factureDejaDeclareeDonneUnSoapFault() {
        Source req = declaration("1234567A/M/A/000", "FAC-TEST-0003", "50.000");
        client.sendRequest(withPayload(req)).andExpect(noFault());
        client.sendRequest(withPayload(declaration("1234567A/M/A/000", "FAC-TEST-0003", "50.000")))
                .andExpect(clientOrSenderFault())
                .andExpect(xpath("//e:ErreurFiscale/e:code", NAMESPACES).evaluatesTo("DEJA_DECLAREE"));
    }

    @Test
    void consulterUneDeclarationInconnueDonneUnSoapFault() {
        client.sendRequest(withPayload(xml("<e:ConsulterDeclarationRequest xmlns:e=\"" + NS + "\">"
                        + "<e:numeroDeclaration>DECL-0000-999999</e:numeroDeclaration></e:ConsulterDeclarationRequest>")))
                .andExpect(clientOrSenderFault());
    }

    private static Source declaration(String matricule, String invoice, String totalHt) {
        return xml("<e:DeclarerFactureRequest xmlns:e=\"" + NS + "\">"
                + "<e:matriculeFiscalVendeur>" + matricule + "</e:matriculeFiscalVendeur>"
                + "<e:numeroFacture>" + invoice + "</e:numeroFacture>"
                + "<e:dateFacture>2026-11-30</e:dateFacture>"
                + "<e:totalHT>" + totalHt + "</e:totalHT>"
                + "<e:ligne><e:designation>Clavier USB</e:designation><e:quantite>2</e:quantite>"
                + "<e:prixUnitaireHT>50.000</e:prixUnitaireHT></e:ligne>"
                + "</e:DeclarerFactureRequest>");
    }

    private static Source xml(String payload) {
        return new org.springframework.xml.transform.StringSource(payload);
    }
}
