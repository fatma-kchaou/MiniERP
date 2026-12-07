package tn.minierp.inventory.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import tn.minierp.inventory.dto.ShopDtos.ShopCategory;
import tn.minierp.inventory.dto.ShopDtos.ShopPage;
import tn.minierp.inventory.dto.ShopDtos.ShopProduct;
import tn.minierp.inventory.service.ShopCatalogService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog")
@Tag(name = "Boutique", description = "Catalogue public de la boutique en ligne (sans jeton). Le stock exact n'est pas exposé.")
public class ShopCatalogController {

    private final ShopCatalogService service;

    public ShopCatalogController(ShopCatalogService service) {
        this.service = service;
    }

    @GetMapping("/products")
    @Operation(summary = "Parcourir le catalogue",
            description = "Pagination (page à partir de 0), filtre par catégorie, recherche par nom ou description, "
                    + "tri : name, priceAsc, priceDesc, newest.")
    public ShopPage products(@RequestParam(required = false) Long categoryId,
                             @RequestParam(required = false) String q,
                             @RequestParam(required = false) String sort,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "12") int size) {
        return service.search(categoryId, q, sort, page, size);
    }

    @GetMapping("/products/{id}")
    @Operation(summary = "Fiche produit")
    @ApiResponse(responseCode = "404", description = "Produit introuvable")
    public ShopProduct product(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/categories")
    @Operation(summary = "Catégories de la boutique avec leur nombre de produits")
    public List<ShopCategory> categories() {
        return service.categories();
    }
}
