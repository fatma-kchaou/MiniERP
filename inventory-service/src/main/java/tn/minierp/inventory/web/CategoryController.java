package tn.minierp.inventory.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.minierp.inventory.dto.InventoryDtos.CategoryRequest;
import tn.minierp.inventory.dto.InventoryDtos.CategoryResponse;
import tn.minierp.inventory.service.CatalogService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/categories")
@Tag(name = "Catégories", description = "Catégories de produits")
public class CategoryController {

    private final CatalogService service;

    public CategoryController(CatalogService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister les catégories")
    public List<CategoryResponse> list() {
        return service.listCategories();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'une catégorie")
    public CategoryResponse get(@PathVariable Long id) {
        return service.getCategory(id);
    }

    @PostMapping
    @Operation(summary = "Créer une catégorie (ADMIN, MANAGER)")
    @ApiResponse(responseCode = "201", description = "Catégorie créée")
    @ApiResponse(responseCode = "409", description = "Nom déjà utilisé")
    public ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest req) {
        CategoryResponse c = service.createCategory(req);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(c.id()).toUri()).body(c);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une catégorie (ADMIN, MANAGER)")
    public CategoryResponse update(@PathVariable Long id, @Valid @RequestBody CategoryRequest req) {
        return service.updateCategory(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une catégorie vide (ADMIN, MANAGER)")
    @ApiResponse(responseCode = "409", description = "La catégorie contient des produits")
    public void delete(@PathVariable Long id) {
        service.deleteCategory(id);
    }
}
