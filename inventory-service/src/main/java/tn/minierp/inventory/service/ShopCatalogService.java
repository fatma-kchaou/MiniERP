package tn.minierp.inventory.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.inventory.domain.Category;
import tn.minierp.inventory.domain.Product;
import tn.minierp.inventory.dto.ShopDtos.ShopCategory;
import tn.minierp.inventory.dto.ShopDtos.ShopPage;
import tn.minierp.inventory.dto.ShopDtos.ShopProduct;
import tn.minierp.inventory.exception.ResourceNotFoundException;
import tn.minierp.inventory.repository.CategoryRepository;
import tn.minierp.inventory.repository.ProductRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

/** Catalogue public de la boutique en ligne : lecture seule, prix TTC, disponibilité sans stock exact. */
@Service
@Transactional(readOnly = true)
public class ShopCatalogService {

    private static final int MAX_PAGE_SIZE = 48;

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final BigDecimal vatRate;

    public ShopCatalogService(ProductRepository products, CategoryRepository categories,
                              @Value("${FISCAL_VAT_RATE:0.19}") BigDecimal vatRate) {
        this.products = products;
        this.categories = categories;
        this.vatRate = vatRate;
    }

    public ShopPage search(Long categoryId, String q, String sort, int page, int size) {
        String s = q == null || q.isBlank() ? null : q.trim().toLowerCase(java.util.Locale.ROOT);
        boolean deep = s != null && s.length() >= 3;      // 1-2 lettres : début des mots seulement
        int p = Math.max(page, 0);
        int n = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<Product> result = products.shopSearch(categoryId, s, deep, PageRequest.of(p, n, sortOf(sort)));
        return new ShopPage(result.map(this::toShop).getContent(), p, n, result.getTotalElements(), result.getTotalPages());
    }

    public ShopProduct get(Long id) {
        return toShop(products.findWithCategoryById(id).orElseThrow(() -> new ResourceNotFoundException("Produit", id)));
    }

    public List<ShopCategory> categories() {
        return categories.findAll().stream()
                .sorted(Comparator.comparing(Category::getName, String.CASE_INSENSITIVE_ORDER))
                .map(c -> new ShopCategory(c.getId(), c.getName(), c.getDescription(), products.countByCategoryId(c.getId())))
                .toList();
    }

    private static Sort sortOf(String sort) {
        if (sort == null) return Sort.by("name");
        return switch (sort) {
            case "priceAsc" -> Sort.by("price").ascending();
            case "priceDesc" -> Sort.by("price").descending();
            case "newest" -> Sort.by("id").descending();
            default -> Sort.by("name");
        };
    }

    private ShopProduct toShop(Product p) {
        BigDecimal ht = p.getPrice().setScale(3, RoundingMode.HALF_UP);
        BigDecimal ttc = ht.add(ht.multiply(vatRate)).setScale(3, RoundingMode.HALF_UP);
        int stock = p.getStockQuantity() == null ? 0 : p.getStockQuantity();
        Category c = p.getCategory();
        return new ShopProduct(p.getId(), p.getName(), p.getDescription(), ht, ttc,
                c == null ? null : c.getId(), c == null ? null : c.getName(), p.getImageUrl(),
                stock > 0, stock > 0 && stock <= p.getMinStockLevel());
    }
}
