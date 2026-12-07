package tn.minierp.sales.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import tn.minierp.sales.dto.CompanyDtos.CompanyRequest;
import tn.minierp.sales.dto.CompanyDtos.CompanyResponse;
import tn.minierp.sales.service.CompanyService;

@RestController
@RequestMapping("/api/v1/company")
@Tag(name = "Entreprise", description = "En-tête des factures et matricule fiscal (lecture : employés ; modification : ADMIN)")
public class CompanyController {

    private final CompanyService service;

    public CompanyController(CompanyService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Informations de l'entreprise")
    public CompanyResponse get() {
        return service.get();
    }

    @PutMapping
    @Operation(summary = "Modifier les informations de l'entreprise (ADMIN, contrôlé par la gateway)")
    @ApiResponse(responseCode = "400", description = "Données invalides (ex. matricule fiscal mal formé)")
    public CompanyResponse update(@Valid @RequestBody CompanyRequest req,
                                  @Parameter(hidden = true) @RequestHeader(value = "X-User-Email", required = false) String admin) {
        return service.update(req, admin);
    }
}
