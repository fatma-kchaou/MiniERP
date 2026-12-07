package tn.minierp.analytics.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.analytics.domain.SaleRecord;
import tn.minierp.analytics.repository.SaleRecordRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Logique métier des statistiques : enregistrer une vente, calculer un rapport sur une période. */
@Service
public class AnalyticsService {

    public record Report(long salesCount, BigDecimal revenueHt, BigDecimal vatCollected, BigDecimal revenueTtc) {
    }

    private final SaleRecordRepository records;
    private final ZoneId zone;

    public AnalyticsService(SaleRecordRepository records, tn.minierp.analytics.repository.SaleLineRepository lines,
                            @Value("${ANALYTICS_ZONE:Africa/Tunis}") String zone) {
        this.records = records;
        this.lines = lines;
        this.zone = ZoneId.of(zone);
    }

    private final tn.minierp.analytics.repository.SaleLineRepository lines;

    public record Line(long productId, String productName, int quantity) {
    }

    /** Remplace les lignes d'une vente (idempotent, comme record). Les quantités nulles ou négatives sont ignorées. */
    @Transactional
    public void recordLines(Long saleId, java.util.List<Line> saleLines, Instant date) {
        lines.deleteBySaleId(saleId);
        for (Line l : saleLines) {
            if (l.productId() <= 0 || l.quantity() <= 0) {
                continue;
            }
            tn.minierp.analytics.domain.SaleLineRecord r = new tn.minierp.analytics.domain.SaleLineRecord();
            r.setSaleId(saleId);
            r.setProductId(l.productId());
            r.setProductName(l.productName());
            r.setQuantity(l.quantity());
            r.setSaleDate(date);
            lines.save(r);
        }
    }

    /** Vente annulée : elle disparaît des statistiques et des lignes (sans erreur si elle était inconnue). */
    @Transactional
    public void remove(Long saleId) {
        lines.deleteBySaleId(saleId);
        records.findBySaleId(saleId).ifPresent(records::delete);
    }

    /** Idempotent : renvoyer deux fois la même vente met à jour l'enregistrement au lieu de le doubler. */
    @Transactional
    public SaleRecord record(Long saleId, String invoice, BigDecimal ht, BigDecimal tva, BigDecimal ttc, Instant date) {
        SaleRecord r = records.findBySaleId(saleId).orElseGet(SaleRecord::new);
        r.setSaleId(saleId);
        r.setInvoiceNumber(invoice);
        r.setTotalHt(ht);
        r.setTotalTva(tva);
        r.setTotalTtc(ttc);
        r.setSaleDate(date);
        return records.save(r);
    }

    /** Rapport du jour « from » inclus au jour « to » inclus. */
    @Transactional(readOnly = true)
    public Report report(LocalDate from, LocalDate to) {
        Instant start = from.atStartOfDay(zone).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(zone).toInstant();
        return new Report(records.countBySaleDateGreaterThanEqualAndSaleDateLessThan(start, end),
                records.sumHt(start, end), records.sumTva(start, end), records.sumTtc(start, end));
    }

    public LocalDate dayOf(Instant instant) {
        return instant.atZone(zone).toLocalDate();
    }

    public LocalDate today() {
        return LocalDate.now(zone);
    }
}
