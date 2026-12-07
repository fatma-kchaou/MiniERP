package tn.minierp.einvoice.config;

import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.config.annotation.EnableWs;
import org.springframework.ws.soap.server.endpoint.SoapFaultDefinition;
import tn.minierp.einvoice.fault.FiscalFaultException;
import tn.minierp.einvoice.fault.FiscalFaultResolver;

import java.util.Properties;
import org.springframework.ws.transport.http.MessageDispatcherServlet;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.springframework.xml.xsd.XsdSchema;

/**
 * Publication SOAP contract-first : le WSDL est GÉNÉRÉ à partir de xsd/einvoice.xsd.
 * WSDL : http://localhost:8096/ws/einvoice.wsdl
 */
@EnableWs
@Configuration
public class WebServiceConfig {

    @Bean
    public ServletRegistrationBean<MessageDispatcherServlet> messageDispatcherServlet(ApplicationContext ctx) {
        MessageDispatcherServlet servlet = new MessageDispatcherServlet();
        servlet.setApplicationContext(ctx);
        servlet.setTransformWsdlLocations(true);
        return new ServletRegistrationBean<>(servlet, "/ws/*");
    }

    @Bean(name = "einvoice")
    public DefaultWsdl11Definition einvoiceWsdl(XsdSchema einvoiceSchema) {
        DefaultWsdl11Definition wsdl = new DefaultWsdl11Definition();
        wsdl.setPortTypeName("EinvoicePort");
        wsdl.setLocationUri("/ws");
        wsdl.setTargetNamespace("http://minierp.tn/einvoice");
        wsdl.setSchema(einvoiceSchema);
        return wsdl;
    }

    /**
     * SOAP Fault : FiscalFaultException → faultcode Client + détail ErreurFiscale ;
     * toute autre erreur → faultcode Server.
     */
    @Bean
    public FiscalFaultResolver fiscalFaultResolver() throws Exception {
        FiscalFaultResolver resolver = new FiscalFaultResolver();
        Properties mappings = new Properties();
        mappings.setProperty(FiscalFaultException.class.getName(), "CLIENT");
        resolver.setExceptionMappings(mappings);
        SoapFaultDefinition server = new SoapFaultDefinition();
        server.setFaultCode(SoapFaultDefinition.SERVER);
        server.setFaultStringOrReason("Erreur interne de la plateforme fiscale");
        resolver.setDefaultFault(server);
        resolver.setOrder(1);
        return resolver;
    }

    @Bean
    public XsdSchema einvoiceSchema() {
        return new SimpleXsdSchema(new ClassPathResource("xsd/einvoice.xsd"));
    }
}
