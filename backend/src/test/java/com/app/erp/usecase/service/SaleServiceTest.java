
package com.app.erp.usecase.service;

import com.app.erp.adapter.repository.ProductRepository;
import com.app.erp.adapter.repository.SaleRepository;
import com.app.erp.config.FiscalProperties;
import com.app.erp.domain.Product;
import com.app.erp.domain.Sale;
import com.app.erp.usecase.dto.CreateSaleRequest;
import com.app.erp.usecase.dto.SaleItemRequest;
import com.app.erp.usecase.exception.InsufficientStockException;
import com.app.erp.usecase.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;


@ExtendWith(MockitoExtension.class)
class SaleServiceTest {

    @Mock
    private SaleRepository saleRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private InvoiceNumberService invoiceNumberService;

    @Mock
    private FiscalProperties fiscalProperties;

    @InjectMocks
    private SaleService saleService;

    private Product testProduct1;
    private Product testProduct2;

    @BeforeEach
    void setUp() {
        // Setup test products
        testProduct1 = new Product();
        testProduct1.setId(1L);
        testProduct1.setName("Test Product 1");
        testProduct1.setPrice(new BigDecimal("100.000"));
        testProduct1.setStockQuantity(50);

        testProduct2 = new Product();
        testProduct2.setId(2L);
        testProduct2.setName("Test Product 2");
        testProduct2.setPrice(new BigDecimal("200.000"));
        testProduct2.setStockQuantity(30);

        // Setup fiscal properties defaults
        when(fiscalProperties.getDefaultVatRate()).thenReturn(new BigDecimal("0.19"));
        when(fiscalProperties.getStampDuty()).thenReturn(new BigDecimal("1.000"));
    }

    @Test
    void testCreateSale_WithDefaultVatRate_CalculatesTotalsCorrectly() {
        // Arrange
        SaleItemRequest item1 = new SaleItemRequest();
        item1.setProductId(1L);
        item1.setQuantity(2);
        // vatRate is null, so default 0.19 should be used

        CreateSaleRequest request = new CreateSaleRequest();
        request.setItems(Arrays.asList(item1));

        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct1));
        when(invoiceNumberService.generateNextInvoiceNumber()).thenReturn("INV-2025-00001");
        when(saleRepository.save(any(Sale.class))).thenAnswer(invocation -> {
            Sale sale = invocation.getArgument(0);
            sale.setId(1L);
            return sale;
        });

        // Act
        Sale result = saleService.createSale(request);

        // Assert
        assertNotNull(result);
        assertEquals("INV-2025-00001", result.getInvoiceNumber());
        
        // Expected calculations:
        // Base HT = 100.000 * 2 = 200.000
        // VAT (19%) = 200.000 * 0.19 = 38.000
        // Stamp duty = 1.000
        // Total TTC = 200.000 + 38.000 + 1.000 = 239.000
        
        assertEquals(new BigDecimal("200.000"), result.getTotalHt());
        assertEquals(new BigDecimal("38.000"), result.getTotalTva());
        assertEquals(new BigDecimal("1.000"), result.getStampDuty());
        assertEquals(new BigDecimal("239.000"), result.getTotalTtc());
        
        // Verify stock was decremented
        assertEquals(48, testProduct1.getStockQuantity());
        verify(productRepository, times(1)).save(testProduct1);
    }

    @Test
    void testCreateSale_WithCustomVatRate_CalculatesTotalsCorrectly() {
        // Arrange
        SaleItemRequest item1 = new SaleItemRequest();
        item1.setProductId(1L);
        item1.setQuantity(1);
        item1.setVatRate(new BigDecimal("0.07")); // Custom 7% VAT

        CreateSaleRequest request = new CreateSaleRequest();
        request.setItems(Arrays.asList(item1));

        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct1));
        when(invoiceNumberService.generateNextInvoiceNumber()).thenReturn("INV-2025-00002");
        when(saleRepository.save(any(Sale.class))).thenAnswer(invocation -> {
            Sale sale = invocation.getArgument(0);
            sale.setId(2L);
            return sale;
        });

        // Act
        Sale result = saleService.createSale(request);

        // Assert
        // Expected calculations:
        // Base HT = 100.000 * 1 = 100.000
        // VAT (7%) = 100.000 * 0.07 = 7.000
        // Stamp duty = 1.000
        // Total TTC = 100.000 + 7.000 + 1.000 = 108.000
        
        assertEquals(new BigDecimal("100.000"), result.getTotalHt());
        assertEquals(new BigDecimal("7.000"), result.getTotalTva());
        assertEquals(new BigDecimal("108.000"), result.getTotalTtc());
    }

    @Test
    void testCreateSale_WithMixedVatRates_CalculatesTotalsCorrectly() {
        // Arrange
        SaleItemRequest item1 = new SaleItemRequest();
        item1.setProductId(1L);
        item1.setQuantity(2);
        item1.setVatRate(new BigDecimal("0.19")); // 19% VAT

        SaleItemRequest item2 = new SaleItemRequest();
        item2.setProductId(2L);
        item2.setQuantity(1);
        item2.setVatRate(new BigDecimal("0.07")); // 7% VAT

        CreateSaleRequest request = new CreateSaleRequest();
        request.setItems(Arrays.asList(item1, item2));

        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct1));
        when(productRepository.findById(2L)).thenReturn(Optional.of(testProduct2));
        when(invoiceNumberService.generateNextInvoiceNumber()).thenReturn("INV-2025-00003");
        when(saleRepository.save(any(Sale.class))).thenAnswer(invocation -> {
            Sale sale = invocation.getArgument(0);
            sale.setId(3L);
            return sale;
        });

        // Act
        Sale result = saleService.createSale(request);

        // Assert
        // Expected calculations:
        // Item 1: Base HT = 100.000 * 2 = 200.000, VAT (19%) = 38.000
        // Item 2: Base HT = 200.000 * 1 = 200.000, VAT (7%) = 14.000
        // Total HT = 200.000 + 200.000 = 400.000
        // Total VAT = 38.000 + 14.000 = 52.000
        // Stamp duty = 1.000
        // Total TTC = 400.000 + 52.000 + 1.000 = 453.000
        
        assertEquals(new BigDecimal("400.000"), result.getTotalHt());
        assertEquals(new BigDecimal("52.000"), result.getTotalTva());
        assertEquals(new BigDecimal("1.000"), result.getStampDuty());
        assertEquals(new BigDecimal("453.000"), result.getTotalTtc());
        
        assertEquals(2, result.getItems().size());
    }

    @Test
    void testCreateSale_WithZeroVatRate_CalculatesTotalsCorrectly() {
        // Arrange
        SaleItemRequest item1 = new SaleItemRequest();
        item1.setProductId(1L);
        item1.setQuantity(3);
        item1.setVatRate(BigDecimal.ZERO); // 0% VAT (exempt)

        CreateSaleRequest request = new CreateSaleRequest();
        request.setItems(Arrays.asList(item1));

        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct1));
        when(invoiceNumberService.generateNextInvoiceNumber()).thenReturn("INV-2025-00004");
        when(saleRepository.save(any(Sale.class))).thenAnswer(invocation -> {
            Sale sale = invocation.getArgument(0);
            sale.setId(4L);
            return sale;
        });

        // Act
        Sale result = saleService.createSale(request);

        // Assert
        // Expected calculations:
        // Base HT = 100.000 * 3 = 300.000
        // VAT (0%) = 0.000
        // Stamp duty = 1.000
        // Total TTC = 300.000 + 0.000 + 1.000 = 301.000
        
        assertEquals(new BigDecimal("300.000"), result.getTotalHt());
        assertEquals(new BigDecimal("0.000"), result.getTotalTva());
        assertEquals(new BigDecimal("301.000"), result.getTotalTtc());
    }

    @Test
    void testCreateSale_InsufficientStock_ThrowsException() {
        // Arrange
        SaleItemRequest item1 = new SaleItemRequest();
        item1.setProductId(1L);
        item1.setQuantity(100); // More than available (50)

        CreateSaleRequest request = new CreateSaleRequest();
        request.setItems(Arrays.asList(item1));

        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct1));

        // Act & Assert
        assertThrows(InsufficientStockException.class, () -> {
            saleService.createSale(request);
        });

        // Verify stock was NOT decremented
        assertEquals(50, testProduct1.getStockQuantity());
        verify(productRepository, never()).save(any(Product.class));
        verify(saleRepository, never()).save(any(Sale.class));
    }

    @Test
    void testCreateSale_ProductNotFound_ThrowsException() {
        // Arrange
        SaleItemRequest item1 = new SaleItemRequest();
        item1.setProductId(999L); // Non-existent product
        item1.setQuantity(1);

        CreateSaleRequest request = new CreateSaleRequest();
        request.setItems(Arrays.asList(item1));

        when(productRepository.findById(999L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ResourceNotFoundException.class, () -> {
            saleService.createSale(request);
        });

        verify(saleRepository, never()).save(any(Sale.class));
    }

    @Test
    void testCreateSale_SetsPaymentTermsAndStatus() {
        // Arrange
        SaleItemRequest item1 = new SaleItemRequest();
        item1.setProductId(1L);
        item1.setQuantity(1);

        CreateSaleRequest request = new CreateSaleRequest();
        request.setItems(Arrays.asList(item1));

        when(productRepository.findById(1L)).thenReturn(Optional.of(testProduct1));
        when(invoiceNumberService.generateNextInvoiceNumber()).thenReturn("INV-2025-00005");
        when(saleRepository.save(any(Sale.class))).thenAnswer(invocation -> {
            Sale sale = invocation.getArgument(0);
            sale.setId(5L);
            return sale;
        });

        // Act
        Sale result = saleService.createSale(request);

        // Assert
        assertEquals("COMPLETED", result.getStatus());
        assertEquals("Paiement comptant", result.getPaymentTerms());
        assertNotNull(result.getPaymentDueDate());
        assertNotNull(result.getSaleDate());
        assertEquals(BigDecimal.ZERO, result.getDiscountTotal());
    }
}
