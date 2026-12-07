package tn.minierp.sales.event;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tn.minierp.sales.config.RabbitConfig;
import tn.minierp.sales.domain.Client;
import tn.minierp.sales.domain.FiscalStatus;
import tn.minierp.sales.domain.Sale;
import tn.minierp.sales.domain.SaleChannel;
import tn.minierp.sales.domain.SaleItem;

import java.math.BigDecimal;
import java.net.ConnectException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SaleEventPublisherTest {

    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);

    private static Sale sale() {
        Client c = new Client();
        c.setName("Fatma Kchaou");
        c.setEmail("fatma@exemple.tn");
        Sale s = new Sale();
        s.setClient(c);
        s.setChannel(SaleChannel.ONLINE);
        s.setCustomerEmail("fatma@exemple.tn");
        s.setInvoiceNumber("FAC-2026-000125");
        s.setTotalTtc(new BigDecimal("82.110"));
        s.setFiscalStatus(FiscalStatus.DECLAREE);
        SaleItem i = new SaleItem();
        i.setProductName("Chargeur rapide USB-C 65 W");
        i.setQuantity(1);
        s.addItem(i);
        return s;
    }

    @Test
    void publieVenteCreeeDansLExchangeAvecLaBonneCle() {
        new SaleEventPublisher(rabbit, true, Runnable::run).venteCreee(sale());

        ArgumentCaptor<VenteCreeeEvent> event = ArgumentCaptor.forClass(VenteCreeeEvent.class);
        verify(rabbit).convertAndSend(eq(RabbitConfig.EXCHANGE), eq(RabbitConfig.VENTE_CREEE), event.capture());
        assertThat(event.getValue().type()).isEqualTo("VenteCreee");
        assertThat(event.getValue().eventId()).isNotBlank();
        assertThat(event.getValue().invoiceNumber()).isEqualTo("FAC-2026-000125");
        assertThat(event.getValue().channel()).isEqualTo("ONLINE");
        assertThat(event.getValue().clientEmail()).isEqualTo("fatma@exemple.tn");
        assertThat(event.getValue().items()).extracting(VenteCreeeEvent.Line::productName)
                .containsExactly("Chargeur rapide USB-C 65 W");
    }

    @Test
    void rabbitMqEnPanneNeCassePasLaVente() {
        doThrow(new AmqpConnectException(new ConnectException("Connection refused")))
                .when(rabbit).convertAndSend(anyString(), anyString(), any(Object.class));

        assertThatCode(() -> new SaleEventPublisher(rabbit, true, Runnable::run).venteCreee(sale()))
                .doesNotThrowAnyException();
    }

    @Test
    void desactiveRienNestPublie() {
        new SaleEventPublisher(rabbit, false, Runnable::run).venteCreee(sale());

        verifyNoInteractions(rabbit);
    }
}
