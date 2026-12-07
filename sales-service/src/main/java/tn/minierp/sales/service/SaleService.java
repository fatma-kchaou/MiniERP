package tn.minierp.sales.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.inventory.grpc.v1.ProductResponse;
import tn.minierp.sales.client.AnalyticsClient;
import tn.minierp.sales.client.EinvoiceClient;
import tn.minierp.sales.client.InventoryClient;
import tn.minierp.sales.domain.FiscalStatus;
import tn.minierp.sales.domain.Sale;
import tn.minierp.sales.domain.SaleChannel;
import tn.minierp.sales.domain.SaleItem;
import tn.minierp.sales.domain.SaleStatus;
import tn.minierp.sales.dto.SalesDtos.*;
import tn.minierp.sales.event.SaleEventPublisher;
import tn.minierp.sales.exception.BusinessException;
import tn.minierp.sales.exception.ResourceNotFoundException;
import tn.minierp.sales.repository.SaleRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Year;
import java.util.List;
import java.util.UUID;

/**
 * Orchestration d'une vente (Suivi 2 : appels réels entre services)
 *   ① gRPC GetProduct     → inventory-service : prix et nom si non fournis
 *   ② gRPC ReserveStock   → inventory-service : retire le stock (deadline 2 s)
 *   ③ enregistrement de la vente dans erp_sales
 *   ④ gRPC RecordSale     → analytics-service : statistiques (non bloquant)
 *   ⑤ SOAP DeclarerFacture → einvoice-service : déclaration fiscale
 *   ⑥ RabbitMQ VenteCreee  → événement asynchrone (publish/subscribe), lu par analytics-service
 */
@Service
@Transactional
public class SaleService {

    private static final Logger log = LoggerFactory.getLogger(SaleService.class);

    private final SaleRepository sales;
    private final ClientService clients;
    private final InventoryClient inventory;
    private final AnalyticsClient analytics;
    private final EinvoiceClient einvoice;
    private final BigDecimal vatRate;
    private final BigDecimal stampDuty;

    private final SaleEventPublisher events;

    public SaleService(SaleRepository sales, ClientService clients, InventoryClient inventory,
                       AnalyticsClient analytics, EinvoiceClient einvoice, SaleEventPublisher events,
                       @Value("${FISCAL_VAT_RATE:0.19}") BigDecimal vatRate,
                       @Value("${FISCAL_STAMP_DUTY:1.000}") BigDecimal stampDuty) {
        this.sales = sales;
        this.clients = clients;
        this.inventory = inventory;
        this.analytics = analytics;
        this.einvoice = einvoice;
        this.events = events;
        this.vatRate = vatRate;
        this.stampDuty = stampDuty;
    }

    public SaleResponse create(SaleRequest req, String cashierEmail) {
        return toResponse(record(req, cashierEmail, SaleChannel.POS, null));
    }

    /**
     * Commande de la boutique en ligne : même orchestration qu'une vente caisse (stock gRPC, statistiques gRPC,
     * déclaration fiscale SOAP). Le prix et le nom viennent TOUJOURS du catalogue, jamais du navigateur.
     */
    public Sale recordOnline(Long clientId, List<SaleItemRequest> items, String customerEmail) {
        List<SaleItemRequest> trusted = items.stream()
                .map(i -> new SaleItemRequest(i.productId(), null, i.quantity(), null)).toList();
        return record(new SaleRequest(clientId, trusted), null, SaleChannel.ONLINE, customerEmail);
    }

    private Sale record(SaleRequest req, String cashierEmail, SaleChannel channel, String customerEmail) {
        Sale sale = new Sale();
        sale.setClient(clients.find(req.clientId()));
        sale.setCashierEmail(cashierEmail);
        sale.setChannel(channel);
        sale.setCustomerEmail(customerEmail);
        for (SaleItemRequest i : req.items()) {
            String name = i.productName();
            BigDecimal price = i.unitPrice();
            if (name == null || price == null) {                       // ① gRPC GetProduct
                ProductResponse p = inventory.getProduct(i.productId());
                name = name == null ? p.getName() : name;
                price = price == null ? new BigDecimal(p.getPrice()) : price;
            }
            SaleItem item = new SaleItem();
            item.setProductId(i.productId());
            item.setProductName(name);
            item.setQuantity(i.quantity());
            item.setUnitPrice(price);
            item.setLineHt(price.multiply(BigDecimal.valueOf(i.quantity())).setScale(3, RoundingMode.HALF_UP));
            sale.addItem(item);
        }
        computeTotals(sale);

        String reference = (channel == SaleChannel.ONLINE ? "CMD-" : "VENTE-") + UUID.randomUUID().toString().substring(0, 8);
        List<InventoryClient.Line> lines = lines(sale);
        inventory.reserve(reference, lines);                           // ② gRPC ReserveStock
        Sale saved;
        try {
            saved = sales.saveAndFlush(sale);                          // ③ base erp_sales
            saved.setInvoiceNumber(String.format("FAC-%d-%06d", Year.now().getValue(), saved.getId()));
        } catch (RuntimeException e) {
            log.error("Échec d'enregistrement de la vente {} : remise en stock (compensation)", reference, e);
            inventory.add("COMPENSATION-" + reference, lines);
            throw e;
        }
        analytics.recordSale(saved);                                   // ④ gRPC RecordSale
        applyFiscal(saved, einvoice.declare(saved));                   // ⑤ SOAP DeclarerFacture
        if (events != null) {
            events.venteCreee(saved);                                  // ⑥ RabbitMQ VenteCreee (publié après le commit)
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public List<SaleResponse> list(Long clientId) {
        List<Sale> list = clientId == null ? sales.findAllByOrderBySaleDateDesc()
                : sales.findByClientIdOrderBySaleDateDesc(clientId);
        return list.stream().map(SaleService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public SaleResponse get(Long id) {
        return toResponse(find(id));
    }

    /** Annulation : la vente passe ANNULEE et le stock est remis (gRPC AddStock). */
    public SaleResponse cancel(Long id) {
        return toResponse(cancel(find(id)));
    }

    /** Annule une vente déjà chargée (utilisé aussi par les commandes en ligne). */
    public Sale cancel(Sale s) {
        if (s.getStatus() == SaleStatus.ANNULEE) {
            throw new BusinessException(HttpStatus.CONFLICT, "Cette vente est déjà annulée");
        }
        inventory.add("ANNULATION-" + s.getInvoiceNumber(), lines(s));
        s.setStatus(SaleStatus.ANNULEE);
        analytics.recordCancellation(s);                               // statistiques à jour (non bloquant)
        return s;
    }

    /** Relance la déclaration d'une facture restée EN_ATTENTE_DECLARATION (plateforme fiscale en panne). */
    public SaleResponse declare(Long id) {
        Sale s = find(id);
        if (s.getFiscalStatus() == FiscalStatus.DECLAREE) {
            throw new BusinessException(HttpStatus.CONFLICT, "Cette facture est déjà déclarée : " + s.getDeclarationNumber());
        }
        applyFiscal(s, einvoice.declare(s));
        return toResponse(s);
    }

    /** Calcul fiscal tunisien : TVA (19 % par défaut) + timbre fiscal (1,000 DT par défaut). */
    void computeTotals(Sale s) {
        BigDecimal ht = s.getItems().stream().map(SaleItem::getLineHt).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(3, RoundingMode.HALF_UP);
        BigDecimal tva = ht.multiply(vatRate).setScale(3, RoundingMode.HALF_UP);
        s.setTotalHt(ht);
        s.setTotalTva(tva);
        s.setStampDuty(stampDuty.setScale(3, RoundingMode.HALF_UP));
        s.setTotalTtc(ht.add(tva).add(s.getStampDuty()));
    }

    private static void applyFiscal(Sale s, EinvoiceClient.Result r) {
        s.setFiscalStatus(r.status());
        s.setDeclarationNumber(r.declarationNumber());
        s.setFiscalMessage(r.message());
    }

    private static List<InventoryClient.Line> lines(Sale s) {
        return s.getItems().stream().map(i -> new InventoryClient.Line(i.getProductId(), i.getQuantity())).toList();
    }

    private Sale find(Long id) {
        return sales.findWithItemsById(id).orElseThrow(() -> new ResourceNotFoundException("Vente", id));
    }

    static SaleResponse toResponse(Sale s) {
        return new SaleResponse(s.getId(), s.getInvoiceNumber(), s.getClient().getId(), s.getClient().getName(),
                s.getCashierEmail(), s.getSaleDate(), s.getStatus(), s.getTotalHt(), s.getTotalTva(), s.getStampDuty(),
                s.getTotalTtc(), s.getItems().stream().map(i -> new SaleItemResponse(i.getProductId(),
                i.getProductName(), i.getQuantity(), i.getUnitPrice(), i.getLineHt())).toList(),
                s.getFiscalStatus(), s.getDeclarationNumber(), s.getFiscalMessage(),
                s.getChannel() == null ? SaleChannel.POS : s.getChannel());
    }
}
