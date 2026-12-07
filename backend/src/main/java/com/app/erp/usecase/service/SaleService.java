package com.app.erp.usecase.service;

import com.app.erp.adapter.repository.ClientRepository;
import com.app.erp.adapter.repository.ProductRepository;
import com.app.erp.adapter.repository.SaleRepository;
import com.app.erp.adapter.repository.UserRepository;
import com.app.erp.config.FiscalProperties;
import com.app.erp.domain.Product;
import com.app.erp.domain.Sale;
import com.app.erp.domain.SaleItem;
import com.app.erp.usecase.dto.CreateSaleRequest;
import com.app.erp.usecase.dto.SaleItemRequest;
import com.app.erp.usecase.exception.InsufficientStockException;
import com.app.erp.usecase.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class SaleService {

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final InvoiceNumberService invoiceNumberService;
    private final FiscalProperties fiscalProperties;
    private final UserRepository userRepository;
    private final ClientRepository clientRepository;

    public SaleService(SaleRepository saleRepository, ProductRepository productRepository,
            InvoiceNumberService invoiceNumberService, FiscalProperties fiscalProperties,
            UserRepository userRepository, ClientRepository clientRepository) {
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.invoiceNumberService = invoiceNumberService;
        this.fiscalProperties = fiscalProperties;
        this.userRepository = userRepository;
        this.clientRepository = clientRepository;
    }

    public List<Sale> getAllSales() {
        return saleRepository.findAll();
    }

    public Sale getSaleById(Long id) {
        return saleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sale", "id", id));
    }

    @Transactional
    public Sale createSale(CreateSaleRequest request, String username) {
        Sale sale = new Sale();
        sale.setSaleDate(LocalDateTime.now());
        sale.setStatus("COMPLETED");

        // Set the user who created this sale
        var user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", "username", username));
        sale.setUser(user);

        // Set the client (now mandatory)
        var client = clientRepository.findById(request.getClientId())
                .orElseThrow(() -> new ResourceNotFoundException("Client", "id", request.getClientId()));
        sale.setClient(client);

        // Generate sequential invoice number using database sequence
        sale.setInvoiceNumber(invoiceNumberService.generateNextInvoiceNumber());

        List<SaleItem> saleItems = new ArrayList<>();
        BigDecimal totalHt = BigDecimal.ZERO;
        BigDecimal totalTva = BigDecimal.ZERO;
        BigDecimal discountTotal = BigDecimal.ZERO; // Placeholder (no discount logic yet)
        BigDecimal stampDuty = fiscalProperties.getStampDuty();
        BigDecimal vatRateDefault = fiscalProperties.getDefaultVatRate();

        for (SaleItemRequest itemRequest : request.getItems()) {
            Product product = productRepository.findById(itemRequest.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product", "id", itemRequest.getProductId()));

            // Check stock availability
            if (product.getStockQuantity() < itemRequest.getQuantity()) {
                throw new InsufficientStockException(
                        product.getName(),
                        product.getStockQuantity(),
                        itemRequest.getQuantity()
                );
            }

            // Base HT is current product price (assumed HT) * qty
            BigDecimal baseHt = product.getPrice().multiply(BigDecimal.valueOf(itemRequest.getQuantity()));
            BigDecimal appliedVatRate = itemRequest.getVatRate() != null ? itemRequest.getVatRate() : vatRateDefault;
            BigDecimal vatAmount = baseHt.multiply(appliedVatRate).setScale(3, BigDecimal.ROUND_HALF_UP);
            BigDecimal lineTtc = baseHt.add(vatAmount);

            // Create sale item
            SaleItem saleItem = new SaleItem();
            saleItem.setProduct(product);
            saleItem.setQuantity(itemRequest.getQuantity());
            saleItem.setUnitPrice(product.getPrice());
            saleItem.setSubTotal(baseHt); // Keep existing field semantics
            
            // Initialize discount fields (can be enhanced later)
            saleItem.setDiscountPercent(BigDecimal.ZERO);
            saleItem.setDiscountAmount(BigDecimal.ZERO);
            
            saleItem.setBaseHt(baseHt);
            saleItem.setVatRate(appliedVatRate);
            saleItem.setVatAmount(vatAmount);
            saleItem.setTotalTtc(lineTtc);
            saleItem.setSale(sale);
            saleItems.add(saleItem);

            totalHt = totalHt.add(baseHt);
            totalTva = totalTva.add(vatAmount);

            // Update stock (within transaction)
            product.setStockQuantity(product.getStockQuantity() - itemRequest.getQuantity());
            productRepository.save(product);
        }

        BigDecimal totalTtc = totalHt.add(totalTva).add(stampDuty).subtract(discountTotal);

        sale.setItems(saleItems);
        sale.setTotalAmount(totalTtc); // keep legacy field
        sale.setTotalHt(totalHt);
        sale.setTotalTva(totalTva);
        sale.setTotalTtc(totalTtc);
        sale.setStampDuty(stampDuty);
        sale.setDiscountTotal(discountTotal);
        sale.setPaymentTerms("Paiement comptant");
        sale.setPaymentDueDate(LocalDateTime.now().toLocalDate());

        return saleRepository.save(sale);
    }
}
