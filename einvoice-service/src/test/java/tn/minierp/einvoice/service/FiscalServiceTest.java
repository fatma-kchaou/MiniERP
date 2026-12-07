package tn.minierp.einvoice.service;

import org.junit.jupiter.api.Test;
import tn.minierp.einvoice.fault.FiscalFaultException;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tests unitaires des règles fiscales (sans base ni serveur). */
class FiscalServiceTest {

    private final FiscalService fiscal = new FiscalService(null, new BigDecimal("0.19"), new BigDecimal("1.000"));

    @Test
    void calculeTvaEtTimbre() {
        FiscalService.Taxes t = fiscal.computeTaxes(new BigDecimal("100.000"));
        assertThat(t.vat()).isEqualByComparingTo("19.000");
        assertThat(t.stamp()).isEqualByComparingTo("1.000");
        assertThat(t.ttc()).isEqualByComparingTo("120.000");
    }

    @Test
    void montantNegatifDonneUnSoapFault() {
        assertThatThrownBy(() -> fiscal.computeTaxes(new BigDecimal("-5")))
                .isInstanceOf(FiscalFaultException.class)
                .extracting(e -> ((FiscalFaultException) e).getCode())
                .isEqualTo(FiscalFaultException.Code.MONTANT_NEGATIF);
    }

    @Test
    void matriculeInvalideDonneUnSoapFault() {
        assertThatThrownBy(() -> fiscal.declare("ABC", null, "FAC-1", BigDecimal.TEN))
                .isInstanceOf(FiscalFaultException.class)
                .extracting(e -> ((FiscalFaultException) e).getCode())
                .isEqualTo(FiscalFaultException.Code.MATRICULE_INVALIDE);
    }
}
