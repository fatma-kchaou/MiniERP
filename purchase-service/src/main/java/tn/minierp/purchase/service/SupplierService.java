package tn.minierp.purchase.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.purchase.domain.Supplier;
import tn.minierp.purchase.dto.PurchaseDtos.SupplierRequest;
import tn.minierp.purchase.dto.PurchaseDtos.SupplierResponse;
import tn.minierp.purchase.exception.BusinessException;
import tn.minierp.purchase.exception.ResourceNotFoundException;
import tn.minierp.purchase.repository.PurchaseRepository;
import tn.minierp.purchase.repository.SupplierRepository;

import java.util.List;

@Service
@Transactional
public class SupplierService {

    private final SupplierRepository suppliers;
    private final PurchaseRepository purchases;

    public SupplierService(SupplierRepository suppliers, PurchaseRepository purchases) {
        this.suppliers = suppliers;
        this.purchases = purchases;
    }

    @Transactional(readOnly = true)
    public List<SupplierResponse> list(String search) {
        List<Supplier> list = (search == null || search.isBlank()) ? suppliers.findAll()
                : suppliers.findByNameContainingIgnoreCaseOrderByName(search);
        return list.stream().map(SupplierService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public SupplierResponse get(Long id) {
        return toResponse(find(id));
    }

    public SupplierResponse create(SupplierRequest req) {
        if (req.email() != null && suppliers.existsByEmailIgnoreCase(req.email())) {
            throw new BusinessException(HttpStatus.CONFLICT, "Un fournisseur avec cet e-mail existe déjà");
        }
        Supplier s = new Supplier();
        apply(s, req);
        return toResponse(suppliers.save(s));
    }

    public SupplierResponse update(Long id, SupplierRequest req) {
        Supplier s = find(id);
        apply(s, req);
        return toResponse(s);
    }

    public void delete(Long id) {
        Supplier s = find(id);
        if (purchases.existsBySupplierId(id)) {
            throw new BusinessException(HttpStatus.CONFLICT, "Impossible de supprimer un fournisseur qui a des commandes");
        }
        suppliers.delete(s);
    }

    Supplier find(Long id) {
        return suppliers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Fournisseur", id));
    }

    private static void apply(Supplier s, SupplierRequest r) {
        s.setName(r.name());
        s.setEmail(r.email());
        s.setPhone(r.phone());
        s.setAddress(r.address());
        s.setFiscalNumber(r.fiscalNumber());
    }

    static SupplierResponse toResponse(Supplier s) {
        return new SupplierResponse(s.getId(), s.getName(), s.getEmail(), s.getPhone(), s.getAddress(), s.getFiscalNumber());
    }
}
