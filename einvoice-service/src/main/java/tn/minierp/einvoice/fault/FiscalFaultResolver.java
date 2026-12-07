package tn.minierp.einvoice.fault;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import org.springframework.ws.soap.SoapFault;
import org.springframework.ws.soap.SoapFaultDetail;
import org.springframework.ws.soap.server.endpoint.SoapFaultMappingExceptionResolver;
import tn.minierp.einvoice.ws.ErreurFiscale;

/**
 * Transforme une FiscalFaultException en SOAP Fault :
 *   faultcode   = SOAP-ENV:Client (l'erreur vient de la requête du client)
 *   faultstring = message lisible
 *   detail      = <ErreurFiscale><code>…</code><message>…</message></ErreurFiscale>  (type défini dans le XSD)
 */
public class FiscalFaultResolver extends SoapFaultMappingExceptionResolver {

    private final JAXBContext jaxb;

    public FiscalFaultResolver() throws JAXBException {
        this.jaxb = JAXBContext.newInstance(ErreurFiscale.class);
    }

    @Override
    protected void customizeFault(Object endpoint, Exception ex, SoapFault fault) {
        if (ex instanceof FiscalFaultException fe) {
            ErreurFiscale erreur = new ErreurFiscale();
            erreur.setCode(fe.getCode().name());
            erreur.setMessage(fe.getMessage());
            SoapFaultDetail detail = fault.addFaultDetail();
            try {
                jaxb.createMarshaller().marshal(erreur, detail.getResult());
            } catch (JAXBException e) {
                throw new IllegalStateException("Impossible d'écrire le détail du SOAP Fault", e);
            }
        }
    }
}
