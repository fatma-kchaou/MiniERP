package tn.minierp.inventory.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.minierp.inventory.dto.InventoryDtos.ProductRequest;
import tn.minierp.inventory.dto.InventoryDtos.ProductResponse;
import tn.minierp.inventory.service.CatalogService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Produits", description = "Catalogue des produits. Le stock évolue uniquement par gRPC (ReserveStock, AddStock).")
public class ProductController {

    private final CatalogService service;

    public ProductController(CatalogService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister les produits", description = "Filtres optionnels : catégorie, recherche (nom ou SKU), stock bas.")
    public List<ProductResponse> list(@RequestParam(required = false) Long categoryId,
                                      @RequestParam(required = false) String search,
                                      @RequestParam(defaultValue = "false") boolean lowStock) {
        return service.listProducts(categoryId, search, lowStock);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'un produit")
    @ApiResponse(responseCode = "404", description = "Produit introuvable")
    public ProductResponse get(@PathVariable Long id) {
        return service.getProduct(id);
    }

    @PostMapping
    @Operation(summary = "Créer un produit avec son stock initial (ADMIN, MANAGER)")
    @ApiResponse(responseCode = "201", description = "Produit créé")
    @ApiResponse(responseCode = "409", description = "SKU déjà utilisé")
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest req) {
        ProductResponse p = service.createProduct(req);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(p.id()).toUri()).body(p);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un produit (le stock n'est pas modifiable ici)")
    public ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductRequest req) {
        return service.updateProduct(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un produit (ADMIN, MANAGER)")
    public void delete(@PathVariable Long id) {
        service.deleteProduct(id);
    }
}
