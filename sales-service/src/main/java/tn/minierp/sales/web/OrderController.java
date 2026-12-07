package tn.minierp.sales.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.minierp.sales.dto.OrderDtos.OrderRequest;
import tn.minierp.sales.dto.OrderDtos.OrderResponse;
import tn.minierp.sales.service.OrderService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Commandes en ligne", description = "Boutique : réservé au rôle CUSTOMER (contrôlé par la gateway)")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Valider le panier en commande",
            description = "Prix HT, TVA, timbre et TTC calculés par le serveur à partir du catalogue ; stock réservé "
                    + "par gRPC ReserveStock ; statistiques (gRPC) et déclaration fiscale (SOAP) comme une vente caisse.")
    @ApiResponse(responseCode = "201", description = "Commande confirmée")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Produit introuvable")
    @ApiResponse(responseCode = "409", description = "Stock insuffisant")
    public ResponseEntity<OrderResponse> place(@Valid @RequestBody OrderRequest req,
                                               @Parameter(hidden = true)
                                               @RequestHeader(value = "X-User-Email", required = false) String email) {
        OrderResponse created = service.place(req, email);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri()).body(created);
    }

    @GetMapping("/me")
    @Operation(summary = "Mes commandes (plus récentes d'abord)")
    public List<OrderResponse> mine(@Parameter(hidden = true)
                                    @RequestHeader(value = "X-User-Email", required = false) String email) {
        return service.mine(email);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'une de mes commandes")
    @ApiResponse(responseCode = "404", description = "Commande introuvable ou appartenant à un autre client")
    public OrderResponse get(@PathVariable Long id,
                             @Parameter(hidden = true)
                             @RequestHeader(value = "X-User-Email", required = false) String email) {
        return service.get(id, email);
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Annuler ma commande", description = "Rend le stock réservé (gRPC AddStock).")
    @ApiResponse(responseCode = "409", description = "Commande déjà annulée")
    public OrderResponse cancel(@PathVariable Long id,
                                @Parameter(hidden = true)
                                @RequestHeader(value = "X-User-Email", required = false) String email) {
        return service.cancel(id, email);
    }
}
