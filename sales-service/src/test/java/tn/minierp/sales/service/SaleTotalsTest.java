package tn.minierp.sales.service;

import org.junit.jupiter.api.Test;
import tn.minierp.sales.domain.Sale;
import tn.minierp.sales.domain.SaleItem;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Test unitaire de la logique métier : calcul HT / TVA 19 % / timbre / TTC. */
class SaleTotalsTest {

    private final SaleService service = new SaleService(null, null, null, null, null, null,
            new BigDecimal("0.19"), new BigDecimal("1.000"));

    @Test
    void calculeLesTotauxFiscaux() {
        Sale sale = new Sale();
        sale.addItem(item("45.500", 2));   // 91.000
        sale.addItem(item("9.000", 1));    //  9.000

        service.computeTotals(sale);

        assertThat(sale.getTotalHt()).isEqualByComparingTo("100.000");
        assertThat(sale.getTotalTva()).isEqualByComparingTo("19.000");
        assertThat(sale.getStampDuty()).isEqualByComparingTo("1.000");
        assertThat(sale.getTotalTtc()).isEqualByComparingTo("120.000");
    }

    private static SaleItem item(String price, int qty) {
        SaleItem i = new SaleItem();
        i.setProductId(1L);
        i.setQuantity(qty);
        i.setUnitPrice(new BigDecimal(price));
        i.setLineHt(new BigDecimal(price).multiply(BigDecimal.valueOf(qty)));
        return i;
    }
}
