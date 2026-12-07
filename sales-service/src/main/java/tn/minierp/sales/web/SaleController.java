package tn.minierp.sales.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.minierp.sales.dto.SalesDtos.SaleRequest;
import tn.minierp.sales.dto.SalesDtos.SaleResponse;
import tn.minierp.sales.service.SaleService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/sales")
@Tag(name = "Ventes", description = "Caisse et historique des ventes")
public class SaleController {

    private final SaleService service;

    public SaleController(SaleService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Historique des ventes (filtre optionnel par client)")
    public List<SaleResponse> list(@RequestParam(required = false) Long clientId) {
        return service.list(clientId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'une vente")
    @ApiResponse(responseCode = "404", description = "Vente introuvable")
    public SaleResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @Operation(summary = "Enregistrer une vente", description = "Calcule HT, TVA, timbre fiscal et TTC, "
            + "retire le stock (gRPC ReserveStock vers inventory-service), alimente les statistiques "
            + "(gRPC RecordSale vers analytics-service) et déclare la facture (SOAP DeclarerFacture vers einvoice-service).")
    @ApiResponse(responseCode = "201", description = "Vente créée")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Client ou produit introuvable")
    @ApiResponse(responseCode = "409", description = "Stock insuffisant (gRPC FAILED_PRECONDITION)")
    @ApiResponse(responseCode = "503", description = "Service de stock indisponible")
    public ResponseEntity<SaleResponse> create(@Valid @RequestBody SaleRequest req,
                                               @Parameter(hidden = true)
                                               @RequestHeader(value = "X-User-Email", required = false) String cashier) {
        SaleResponse created = service.create(req, cashier);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri()).body(created);
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Annuler une vente", description = "Remet les articles en stock (gRPC AddStock).")
    @ApiResponse(responseCode = "409", description = "Vente déjà annulée")
    public SaleResponse cancel(@PathVariable Long id) {
        return service.cancel(id);
    }

    @PatchMapping("/{id}/declare")
    @Operation(summary = "Relancer la déclaration fiscale",
            description = "Pour une facture REJETEE ou EN_ATTENTE_DECLARATION : rappelle einvoice-service (SOAP).")
    @ApiResponse(responseCode = "409", description = "Facture déjà déclarée")
    public SaleResponse declare(@PathVariable Long id) {
        return service.declare(id);
    }
}
