package tn.minierp.sales.client;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.WebServiceIOException;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.client.SoapFaultClientException;
import tn.minierp.sales.domain.FiscalStatus;
import tn.minierp.sales.domain.Sale;
import tn.minierp.sales.domain.SaleItem;
import tn.minierp.sales.einvoice.ws.DeclarerFactureRequest;
import tn.minierp.sales.einvoice.ws.DeclarerFactureResponse;
import tn.minierp.sales.einvoice.ws.LigneFacture;

import javax.xml.datatype.DatatypeFactory;
import java.math.BigInteger;
import java.time.ZoneId;

/**
 * Client SOAP vers einvoice-service (plateforme fiscale simulée).
 * Trois cas :
 *  - réponse normale        → DECLAREE + numéro de déclaration
 *  - SOAP Fault             → REJETEE + message du Fault (ex. matricule invalide)
 *  - service injoignable    → EN_ATTENTE_DECLARATION (la vente n'est pas bloquée)
 *
 * Résilience (US-39, Resilience4j, réglages dans application.yml) :
 *  - Retry « einvoice » : nouvelles tentatives avec backoff exponentiel si le service ne répond pas ;
 *  - CircuitBreaker « einvoice » : après trop d'échecs, le circuit s'ouvre et on passe directement en
 *    EN_ATTENTE_DECLARATION sans attendre les timeouts (CallNotPermittedException).
 * Un SOAP Fault est une réponse métier : il n'est ni réessayé ni compté comme panne.
 */
@Component
public class EinvoiceClient {

    private static final Logger log = LoggerFactory.getLogger(EinvoiceClient.class);

    public record Result(FiscalStatus status, String declarationNumber, String message) {
    }

    private final WebServiceTemplate template;
    private final tn.minierp.sales.service.CompanyService company;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    public EinvoiceClient(WebServiceTemplate template,
                          tn.minierp.sales.service.CompanyService company,
                          CircuitBreakerRegistry circuitBreakers, RetryRegistry retries) {
        this.template = template;
        this.company = company;
        this.circuitBreaker = circuitBreakers.circuitBreaker("einvoice");
        this.retry = retries.retry("einvoice");
    }

    public Result declare(Sale sale) {
        DeclarerFactureRequest request = toRequest(sale);
        try {
            DeclarerFactureResponse res = Retry.decorateSupplier(retry, CircuitBreaker.decorateSupplier(circuitBreaker,
                    () -> (DeclarerFactureResponse) template.marshalSendAndReceive(request))).get();
            log.info("SOAP DeclarerFacture {} → {}", sale.getInvoiceNumber(), res.getNumeroDeclaration());
            return new Result(FiscalStatus.DECLAREE, res.getNumeroDeclaration(), "Déclaration " + res.getStatut());
        } catch (SoapFaultClientException fault) {
            log.warn("SOAP Fault pour {} : {}", sale.getInvoiceNumber(), fault.getFaultStringOrReason());
            return new Result(FiscalStatus.REJETEE, null, fault.getFaultStringOrReason());
        } catch (CallNotPermittedException open) {
            log.warn("Circuit einvoice OUVERT : {} mise en attente sans appel", sale.getInvoiceNumber());
            return new Result(FiscalStatus.EN_ATTENTE_DECLARATION, null,
                    "Plateforme fiscale en panne (circuit ouvert), déclaration à relancer");
        } catch (WebServiceIOException down) {
            log.warn("einvoice-service injoignable pour {} : {}", sale.getInvoiceNumber(), down.getMessage());
            return new Result(FiscalStatus.EN_ATTENTE_DECLARATION, null, "Plateforme fiscale indisponible, à relancer");
        }
    }

    private DeclarerFactureRequest toRequest(Sale s) {
        DeclarerFactureRequest req = new DeclarerFactureRequest();
        req.setMatriculeFiscalVendeur(company.fiscalNumber());
        String clientTaxId = s.getClient().getFiscalNumber();
        if (clientTaxId != null && !clientTaxId.isBlank()) {
            req.setMatriculeFiscalClient(clientTaxId);
        }
        req.setNumeroFacture(s.getInvoiceNumber());
        try {
            req.setDateFacture(DatatypeFactory.newInstance().newXMLGregorianCalendar(
                    s.getSaleDate().atZone(ZoneId.systemDefault()).toLocalDate().toString()));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        req.setTotalHT(s.getTotalHt());
        for (SaleItem i : s.getItems()) {
            LigneFacture l = new LigneFacture();
            l.setDesignation(i.getProductName() == null ? "Produit " + i.getProductId() : i.getProductName());
            l.setQuantite(BigInteger.valueOf(i.getQuantity()));
            l.setPrixUnitaireHT(i.getUnitPrice());
            req.getLigne().add(l);
        }
        return req;
    }
}
