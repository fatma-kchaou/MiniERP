package tn.minierp.inventory.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.inventory.domain.Category;
import tn.minierp.inventory.domain.Product;
import tn.minierp.inventory.dto.InventoryDtos.*;
import tn.minierp.inventory.exception.BusinessException;
import tn.minierp.inventory.exception.ResourceNotFoundException;
import tn.minierp.inventory.repository.CategoryRepository;
import tn.minierp.inventory.repository.ProductRepository;

import java.util.List;

@Service
@Transactional
public class CatalogService {

    private final CategoryRepository categories;
    private final ProductRepository products;

    public CatalogService(CategoryRepository categories, ProductRepository products) {
        this.categories = categories;
        this.products = products;
    }

    // ---------- catégories ----------

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories() {
        return categories.findAll().stream().map(CatalogService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse getCategory(Long id) {
        return toResponse(category(id));
    }

    public CategoryResponse createCategory(CategoryRequest req) {
        if (categories.existsByNameIgnoreCase(req.name())) {
            throw new BusinessException(HttpStatus.CONFLICT, "Cette catégorie existe déjà");
        }
        Category c = new Category();
        c.setName(req.name());
        c.setDescription(req.description());
        return toResponse(categories.save(c));
    }

    public CategoryResponse updateCategory(Long id, CategoryRequest req) {
        Category c = category(id);
        c.setName(req.name());
        c.setDescription(req.description());
        return toResponse(c);
    }

    public void deleteCategory(Long id) {
        Category c = category(id);
        if (products.existsByCategoryId(id)) {
            throw new BusinessException(HttpStatus.CONFLICT, "La catégorie contient des produits");
        }
        categories.delete(c);
    }

    // ---------- produits ----------

    @Transactional(readOnly = true)
    public List<ProductResponse> listProducts(Long categoryId, String search, boolean lowStock) {
        String s = (search == null || search.isBlank()) ? null : search.trim();
        return products.search(categoryId, s, lowStock).stream().map(CatalogService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getProduct(Long id) {
        return toResponse(product(id));
    }

    public ProductResponse createProduct(ProductRequest req) {
        if (products.existsBySkuIgnoreCase(req.sku())) {
            throw new BusinessException(HttpStatus.CONFLICT, "Ce code article (SKU) existe déjà");
        }
        Product p = new Product();
        apply(p, req);
        p.setStockQuantity(req.stockQuantity() == null ? 0 : req.stockQuantity());
        return toResponse(products.save(p));
    }

    /** La quantité en stock n'est pas modifiable ici : elle évolue uniquement par les ventes et les achats. */
    public ProductResponse updateProduct(Long id, ProductRequest req) {
        Product p = product(id);
        if (!p.getSku().equalsIgnoreCase(req.sku()) && products.existsBySkuIgnoreCase(req.sku())) {
            throw new BusinessException(HttpStatus.CONFLICT, "Ce code article (SKU) existe déjà");
        }
        apply(p, req);
        return toResponse(p);
    }

    public void deleteProduct(Long id) {
        products.delete(product(id));
    }

    private void apply(Product p, ProductRequest r) {
        p.setSku(r.sku());
        p.setName(r.name());
        p.setDescription(r.description());
        p.setPrice(r.price());
        p.setCostPrice(r.costPrice());
        if (r.minStockLevel() != null) p.setMinStockLevel(r.minStockLevel());
        p.setCategory(r.categoryId() == null ? null : category(r.categoryId()));
        p.setImageUrl(r.imageUrl() == null || r.imageUrl().isBlank() ? null : r.imageUrl().trim());
    }

    private Category category(Long id) {
        return categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Catégorie", id));
    }

    private Product product(Long id) {
        return products.findWithCategoryById(id).orElseThrow(() -> new ResourceNotFoundException("Produit", id));
    }

    static CategoryResponse toResponse(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getDescription());
    }

    static ProductResponse toResponse(Product p) {
        Category c = p.getCategory();
        return new ProductResponse(p.getId(), p.getSku(), p.getName(), p.getDescription(), p.getPrice(),
                p.getCostPrice(), p.getStockQuantity(), p.getMinStockLevel(), p.isLowStock(),
                c == null ? null : c.getId(), c == null ? null : c.getName(), p.getImageUrl());
    }
}
