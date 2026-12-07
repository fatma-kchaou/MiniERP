package tn.minierp.purchase.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.purchase.client.InventoryClient;
import tn.minierp.purchase.domain.Purchase;
import tn.minierp.purchase.domain.PurchaseItem;
import tn.minierp.purchase.domain.PurchaseStatus;
import tn.minierp.purchase.dto.PurchaseDtos.*;
import tn.minierp.purchase.exception.BusinessException;
import tn.minierp.purchase.exception.ResourceNotFoundException;
import tn.minierp.purchase.repository.PurchaseRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.Year;
import java.util.List;

@Service
@Transactional
public class PurchaseService {

    private final PurchaseRepository purchases;
    private final SupplierService suppliers;
    private final InventoryClient inventory;

    public PurchaseService(PurchaseRepository purchases, SupplierService suppliers, InventoryClient inventory) {
        this.purchases = purchases;
        this.suppliers = suppliers;
        this.inventory = inventory;
    }

    public PurchaseResponse create(PurchaseRequest req, String user) {
        Purchase p = new Purchase();
        p.setSupplier(suppliers.find(req.supplierId()));
        p.setCreatedBy(user);
        for (PurchaseItemRequest i : req.items()) {
            PurchaseItem item = new PurchaseItem();
            item.setProductId(i.productId());
            item.setProductName(i.productName());
            item.setQuantity(i.quantity());
            item.setUnitCost(i.unitCost());
            item.setLineTotal(i.unitCost().multiply(BigDecimal.valueOf(i.quantity())).setScale(3, RoundingMode.HALF_UP));
            p.addItem(item);
        }
        p.setTotalAmount(p.getItems().stream().map(PurchaseItem::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        Purchase saved = purchases.save(p);
        saved.setOrderNumber(String.format("BC-%d-%06d", Year.now().getValue(), saved.getId()));
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<PurchaseResponse> list(PurchaseStatus status) {
        List<Purchase> list = status == null ? purchases.findAllByOrderByOrderDateDesc()
                : purchases.findByStatusOrderByOrderDateDesc(status);
        return list.stream().map(PurchaseService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PurchaseResponse get(Long id) {
        return toResponse(find(id));
    }

    /**
     * Réception de la commande : appel gRPC AddStock vers inventory-service, PUIS passage au statut RECUE.
     * Si le stock ne peut pas être mis à jour, la commande reste COMMANDEE.
     */
    public PurchaseResponse receive(Long id) {
        Purchase p = find(id);
        if (p.getStatus() != PurchaseStatus.COMMANDEE) {
            throw new BusinessException(HttpStatus.CONFLICT, "Seule une commande au statut COMMANDEE peut être réceptionnée");
        }
        inventory.addStock(p.getOrderNumber(), p.getItems().stream()
                .map(i -> new InventoryClient.Line(i.getProductId(), i.getQuantity())).toList());
        p.setStatus(PurchaseStatus.RECUE);
        p.setReceivedDate(Instant.now());
        return toResponse(p);
    }

    public PurchaseResponse cancel(Long id) {
        Purchase p = find(id);
        if (p.getStatus() != PurchaseStatus.COMMANDEE) {
            throw new BusinessException(HttpStatus.CONFLICT, "Seule une commande au statut COMMANDEE peut être annulée");
        }
        p.setStatus(PurchaseStatus.ANNULEE);
        return toResponse(p);
    }

    private Purchase find(Long id) {
        return purchases.findWithItemsById(id).orElseThrow(() -> new ResourceNotFoundException("Commande", id));
    }

    static PurchaseResponse toResponse(Purchase p) {
        return new PurchaseResponse(p.getId(), p.getOrderNumber(), p.getSupplier().getId(), p.getSupplier().getName(),
                p.getCreatedBy(), p.getOrderDate(), p.getReceivedDate(), p.getStatus(), p.getTotalAmount(),
                p.getItems().stream().map(i -> new PurchaseItemResponse(i.getProductId(), i.getProductName(),
                        i.getQuantity(), i.getUnitCost(), i.getLineTotal())).toList());
    }
}
