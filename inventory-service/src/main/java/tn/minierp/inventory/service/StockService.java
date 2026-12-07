package tn.minierp.inventory.service;

import io.grpc.Status;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.inventory.domain.Product;
import tn.minierp.inventory.grpc.StockException;
import tn.minierp.inventory.repository.ProductRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Seul endroit où le stock est modifié. Appelé par les RPC gRPC ReserveStock et AddStock.
 * Chaque opération est « tout ou rien » : si une ligne échoue, la transaction annule toutes les autres.
 */
@Service
public class StockService {

    private final ProductRepository products;

    public StockService(ProductRepository products) {
        this.products = products;
    }

    /** Retire du stock (vente). Lève FAILED_PRECONDITION si une quantité n'est pas disponible. */
    @Transactional
    public List<Product> reserve(Map<Long, Integer> lines) {
        validate(lines);
        List<Product> updated = new ArrayList<>();
        for (Map.Entry<Long, Integer> line : lines.entrySet()) {
            Product p = lock(line.getKey());
            int wanted = line.getValue();
            if (p.getStockQuantity() < wanted) {
                throw new StockException(Status.Code.FAILED_PRECONDITION, String.format(
                        "Stock insuffisant pour %s (%s) : disponible %d, demandé %d",
                        p.getName(), p.getSku(), p.getStockQuantity(), wanted));
            }
            p.setStockQuantity(p.getStockQuantity() - wanted);
            updated.add(p);
        }
        return updated;
    }

    /** Ajoute du stock (réception d'une commande fournisseur ou annulation d'une vente). */
    @Transactional
    public List<Product> add(Map<Long, Integer> lines) {
        validate(lines);
        List<Product> updated = new ArrayList<>();
        for (Map.Entry<Long, Integer> line : lines.entrySet()) {
            Product p = lock(line.getKey());
            p.setStockQuantity(p.getStockQuantity() + line.getValue());
            updated.add(p);
        }
        return updated;
    }

    @Transactional(readOnly = true)
    public Product get(long productId) {
        return products.findWithCategoryById(productId).orElseThrow(() ->
                new StockException(Status.Code.NOT_FOUND, "Produit introuvable : " + productId));
    }

    @Transactional(readOnly = true)
    public List<Product> lowStock(Long categoryId) {
        return products.search(categoryId, null, true);
    }

    /** Regroupe les lignes d'un même produit (ex. 2 lignes « produit 1 » → une seule quantité). */
    public static Map<Long, Integer> merge(List<long[]> lines) {
        Map<Long, Integer> merged = new LinkedHashMap<>();
        for (long[] l : lines) {
            merged.merge(l[0], (int) l[1], Integer::sum);
        }
        return merged;
    }

    private void validate(Map<Long, Integer> lines) {
        if (lines.isEmpty()) {
            throw new StockException(Status.Code.INVALID_ARGUMENT, "Aucune ligne de stock");
        }
        lines.forEach((id, qty) -> {
            if (id <= 0 || qty <= 0) {
                throw new StockException(Status.Code.INVALID_ARGUMENT,
                        "Ligne invalide (produit " + id + ", quantité " + qty + ") : les valeurs doivent être positives");
            }
        });
    }

    /** Lecture avec verrou en écriture : deux ventes simultanées ne peuvent pas vendre le même dernier article. */
    private Product lock(Long id) {
        return products.findByIdForUpdate(id).orElseThrow(() ->
                new StockException(Status.Code.NOT_FOUND, "Produit introuvable : " + id));
    }
}
