package tn.minierp.purchase.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.minierp.purchase.dto.PurchaseDtos.SupplierRequest;
import tn.minierp.purchase.dto.PurchaseDtos.SupplierResponse;
import tn.minierp.purchase.service.SupplierService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/suppliers")
@Tag(name = "Fournisseurs", description = "Gestion des fournisseurs (ADMIN, MANAGER)")
public class SupplierController {

    private final SupplierService service;

    public SupplierController(SupplierService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister les fournisseurs")
    public List<SupplierResponse> list(@RequestParam(required = false) String search) {
        return service.list(search);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'un fournisseur")
    @ApiResponse(responseCode = "404", description = "Fournisseur introuvable")
    public SupplierResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @Operation(summary = "Créer un fournisseur")
    @ApiResponse(responseCode = "201", description = "Fournisseur créé")
    @ApiResponse(responseCode = "409", description = "E-mail déjà utilisé")
    public ResponseEntity<SupplierResponse> create(@Valid @RequestBody SupplierRequest req) {
        SupplierResponse created = service.create(req);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri()).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un fournisseur")
    public SupplierResponse update(@PathVariable Long id, @Valid @RequestBody SupplierRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un fournisseur")
    @ApiResponse(responseCode = "409", description = "Le fournisseur a des commandes")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
