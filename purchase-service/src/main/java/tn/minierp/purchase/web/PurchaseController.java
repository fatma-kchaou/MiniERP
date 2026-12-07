package tn.minierp.purchase.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.minierp.purchase.domain.PurchaseStatus;
import tn.minierp.purchase.dto.PurchaseDtos.PurchaseRequest;
import tn.minierp.purchase.dto.PurchaseDtos.PurchaseResponse;
import tn.minierp.purchase.service.PurchaseService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/purchases")
@Tag(name = "Commandes fournisseurs", description = "Bons de commande et réception (ADMIN, MANAGER)")
public class PurchaseController {

    private final PurchaseService service;

    public PurchaseController(PurchaseService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister les commandes (filtre optionnel par statut)")
    public List<PurchaseResponse> list(@RequestParam(required = false) PurchaseStatus status) {
        return service.list(status);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'une commande")
    @ApiResponse(responseCode = "404", description = "Commande introuvable")
    public PurchaseResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @Operation(summary = "Créer un bon de commande")
    @ApiResponse(responseCode = "201", description = "Commande créée au statut COMMANDEE")
    public ResponseEntity<PurchaseResponse> create(@Valid @RequestBody PurchaseRequest req,
                                                   @Parameter(hidden = true)
                                                   @RequestHeader(value = "X-User-Email", required = false) String user) {
        PurchaseResponse created = service.create(req, user);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri()).body(created);
    }

    @PatchMapping("/{id}/receive")
    @Operation(summary = "Réceptionner une commande",
            description = "Ajoute les quantités au stock (gRPC AddStock vers inventory-service) puis passe au statut RECUE.")
    @ApiResponse(responseCode = "409", description = "Commande déjà reçue ou annulée")
    @ApiResponse(responseCode = "503", description = "inventory-service indisponible : la commande reste COMMANDEE")
    public PurchaseResponse receive(@PathVariable Long id) {
        return service.receive(id);
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Annuler une commande")
    @ApiResponse(responseCode = "409", description = "Commande déjà reçue ou annulée")
    public PurchaseResponse cancel(@PathVariable Long id) {
        return service.cancel(id);
    }
}
