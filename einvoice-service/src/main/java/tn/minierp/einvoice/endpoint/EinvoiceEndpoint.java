package tn.minierp.einvoice.endpoint;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import tn.minierp.einvoice.domain.Declaration;
import tn.minierp.einvoice.service.FiscalService;
import tn.minierp.einvoice.ws.*;

import javax.xml.datatype.DatatypeConfigurationException;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;
import java.util.GregorianCalendar;

/**
 * Point d'entrée SOAP (contract-first) : les classes *Request / *Response sont GÉNÉRÉES depuis einvoice.xsd.
 * Adresse : http://localhost:8096/ws — WSDL : http://localhost:8096/ws/einvoice.wsdl
 */
@Endpoint
public class EinvoiceEndpoint {

    private static final String NS = "http://minierp.tn/einvoice";
    private static final Logger log = LoggerFactory.getLogger(EinvoiceEndpoint.class);

    private final FiscalService fiscal;
    private final DatatypeFactory datatypes;

    public EinvoiceEndpoint(FiscalService fiscal) throws DatatypeConfigurationException {
        this.fiscal = fiscal;
        this.datatypes = DatatypeFactory.newInstance();
    }

    @PayloadRoot(namespace = NS, localPart = "DeclarerFactureRequest")
    @ResponsePayload
    public DeclarerFactureResponse declarerFacture(@RequestPayload DeclarerFactureRequest req) {
        Declaration d = fiscal.declare(req.getMatriculeFiscalVendeur(), req.getMatriculeFiscalClient(),
                req.getNumeroFacture(), req.getTotalHT());
        log.info("DeclarerFacture : facture {} acceptée → {}", d.getInvoiceNumber(), d.getDeclarationNumber());
        DeclarerFactureResponse res = new DeclarerFactureResponse();
        res.setNumeroDeclaration(d.getDeclarationNumber());
        res.setDateDeclaration(now(d));
        res.setStatut(StatutDeclaration.valueOf(d.getStatus()));
        return res;
    }

    @PayloadRoot(namespace = NS, localPart = "CalculerTaxesRequest")
    @ResponsePayload
    public CalculerTaxesResponse calculerTaxes(@RequestPayload CalculerTaxesRequest req) {
        FiscalService.Taxes t = fiscal.computeTaxes(req.getMontantHT());
        CalculerTaxesResponse res = new CalculerTaxesResponse();
        res.setMontantHT(t.ht());
        res.setTauxTVA(t.vatRate());
        res.setMontantTVA(t.vat());
        res.setTimbreFiscal(t.stamp());
        res.setMontantTTC(t.ttc());
        return res;
    }

    @PayloadRoot(namespace = NS, localPart = "ConsulterDeclarationRequest")
    @ResponsePayload
    public ConsulterDeclarationResponse consulterDeclaration(@RequestPayload ConsulterDeclarationRequest req) {
        Declaration d = fiscal.find(req.getNumeroDeclaration());
        ConsulterDeclarationResponse res = new ConsulterDeclarationResponse();
        res.setNumeroDeclaration(d.getDeclarationNumber());
        res.setNumeroFacture(d.getInvoiceNumber());
        res.setStatut(StatutDeclaration.valueOf(d.getStatus()));
        return res;
    }

    private XMLGregorianCalendar now(Declaration d) {
        GregorianCalendar cal = new GregorianCalendar();
        cal.setTimeInMillis(d.getDeclaredAt().toEpochMilli());
        return datatypes.newXMLGregorianCalendar(cal);
    }
}
