package tn.minierp.sales.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.transport.http.HttpUrlConnectionMessageSender;

import java.time.Duration;

/** Client SOAP vers einvoice-service : WebServiceTemplate + classes JAXB générées depuis einvoice.xsd. */
@Configuration
public class SoapClientConfig {

    @Bean
    public Jaxb2Marshaller einvoiceMarshaller() {
        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();
        marshaller.setPackagesToScan("tn.minierp.sales.einvoice.ws");
        return marshaller;
    }

    @Bean
    public WebServiceTemplate einvoiceTemplate(Jaxb2Marshaller einvoiceMarshaller,
                                               @Value("${EINVOICE_SOAP_URL:http://localhost:8096/ws}") String url,
                                               @Value("${EINVOICE_TIMEOUT_MS:3000}") long timeoutMs) {
        WebServiceTemplate template = new WebServiceTemplate(einvoiceMarshaller);
        template.setDefaultUri(url);
        // Timeouts explicites : on n'attend jamais indéfiniment la plateforme fiscale
        HttpUrlConnectionMessageSender sender = new HttpUrlConnectionMessageSender();
        sender.setConnectionTimeout(Duration.ofMillis(timeoutMs));
        sender.setReadTimeout(Duration.ofMillis(timeoutMs));
        template.setMessageSender(sender);
        return template;
    }
}
