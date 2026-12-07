package com.app.erp.adapter.controller;

import com.app.erp.domain.Sale;
import com.app.erp.usecase.dto.CreateSaleRequest;
import com.app.erp.usecase.service.EmailService;
import com.app.erp.usecase.service.InvoiceService;
import com.app.erp.usecase.service.SaleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sales")
@CrossOrigin(origins = "*")
public class SaleController {

    private final SaleService saleService;
    private final InvoiceService invoiceService;
    private final EmailService emailService;

    public SaleController(SaleService saleService, InvoiceService invoiceService, EmailService emailService) {
        this.saleService = saleService;
        this.invoiceService = invoiceService;
        this.emailService = emailService;
    }

    @GetMapping
    public ResponseEntity<List<Sale>> getAllSales() {
        return ResponseEntity.ok(saleService.getAllSales());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Sale> getSaleById(@PathVariable Long id) {
        return ResponseEntity.ok(saleService.getSaleById(id));
    }

    @PostMapping
    public ResponseEntity<Sale> createSale(@Valid @RequestBody CreateSaleRequest request, Authentication authentication) {
        Sale savedSale = saleService.createSale(request, authentication.getName());
        return ResponseEntity.ok(savedSale);
    }

    @GetMapping("/{id}/invoice")
    public ResponseEntity<byte[]> downloadInvoice(@PathVariable Long id) {
        Sale sale = saleService.getSaleById(id);
        byte[] pdfContent = invoiceService.generateInvoicePdf(sale);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "invoice-" + id + ".pdf");

        return new ResponseEntity<>(pdfContent, headers, HttpStatus.OK);
    }

    @PostMapping("/{id}/email")
    public ResponseEntity<Map<String, String>> emailInvoice(@PathVariable Long id, @RequestParam String email) {
        Sale sale = saleService.getSaleById(id);
        byte[] pdfContent = invoiceService.generateInvoicePdf(sale);

        emailService.sendInvoiceEmail(
                email,
                "Invoice #" + id,
                "Please find attached your invoice for sale #" + id,
                pdfContent,
                "invoice-" + id + ".pdf"
        );

        return ResponseEntity.ok(Map.of("message", "Invoice sent successfully to " + email));
    }
}
