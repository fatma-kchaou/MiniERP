package com.app.erp.usecase.service;

import com.app.erp.adapter.repository.SaleRepository;
import com.app.erp.domain.Sale;
import com.app.erp.domain.SaleItem;
import com.app.erp.usecase.dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class SalesAnalyticsService {

    private final SaleRepository saleRepository;

    public SalesAnalyticsService(SaleRepository saleRepository) {
        this.saleRepository = saleRepository;
    }

    public SalesReportDTO getDailyReport(LocalDate date) {
        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime endOfDay = date.atTime(LocalTime.MAX);
        return generateReport(startOfDay, endOfDay);
    }

    public SalesReportDTO getWeeklyReport(LocalDate endDate) {
        LocalDate startDate = endDate.minusDays(6);
        LocalDateTime startOfWeek = startDate.atStartOfDay();
        LocalDateTime endOfWeek = endDate.atTime(LocalTime.MAX);
        return generateReport(startOfWeek, endOfWeek);
    }

    public SalesReportDTO getMonthlyReport(int year, int month) {
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate endDate = startDate.withDayOfMonth(startDate.lengthOfMonth());
        LocalDateTime startOfMonth = startDate.atStartOfDay();
        LocalDateTime endOfMonth = endDate.atTime(LocalTime.MAX);
        return generateReport(startOfMonth, endOfMonth);
    }

    public SalesReportDTO getCustomRangeReport(LocalDate startDate, LocalDate endDate) {
        LocalDateTime start = startDate.atStartOfDay();
        LocalDateTime end = endDate.atTime(LocalTime.MAX);
        return generateReport(start, end);
    }

    private SalesReportDTO generateReport(LocalDateTime startDate, LocalDateTime endDate) {
        List<Sale> sales = saleRepository.findSalesBetweenDates(startDate, endDate);

        SalesReportDTO report = new SalesReportDTO();

        // Basic metrics
        report.setTotalSales(sales.size());

        BigDecimal totalRevenue = BigDecimal.ZERO;
        BigDecimal totalHt = BigDecimal.ZERO;
        BigDecimal totalTva = BigDecimal.ZERO;
        BigDecimal totalProfit = BigDecimal.ZERO;
        int totalItems = 0;

        Map<Long, ProductSalesData> productSalesMap = new HashMap<>();
        Map<BigDecimal, VatData> vatDataMap = new HashMap<>();
        Map<LocalDate, DailySalesData> dailySalesMap = new TreeMap<>();

        for (Sale sale : sales) {
            // Revenue totals
            totalRevenue = totalRevenue.add(sale.getTotalTtc() != null ? sale.getTotalTtc() : BigDecimal.ZERO);
            totalHt = totalHt.add(sale.getTotalHt() != null ? sale.getTotalHt() : BigDecimal.ZERO);
            totalTva = totalTva.add(sale.getTotalTva() != null ? sale.getTotalTva() : BigDecimal.ZERO);

            // Process sale items
            for (SaleItem item : sale.getItems()) {
                totalItems += item.getQuantity();

                // Calculate profit (revenue - cost)
                BigDecimal revenue = item.getSubTotal() != null ? item.getSubTotal() : BigDecimal.ZERO;
                BigDecimal cost = item.getProduct().getCostPrice() != null
                        ? item.getProduct().getCostPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
                        : BigDecimal.ZERO;
                BigDecimal profit = revenue.subtract(cost);
                totalProfit = totalProfit.add(profit);

                // Product sales tracking
                Long productId = item.getProduct().getId();
                ProductSalesData productData = productSalesMap.getOrDefault(productId,
                        new ProductSalesData(productId, item.getProduct().getName()));
                productData.addSale(item.getQuantity(), revenue, profit);
                productSalesMap.put(productId, productData);

                // VAT breakdown
                BigDecimal vatRate = item.getVatRate();
                VatData vatData = vatDataMap.getOrDefault(vatRate, new VatData(vatRate));
                vatData.addTransaction(item.getSubTotal(), item.getVatAmount());
                vatDataMap.put(vatRate, vatData);
            }

            // Daily sales tracking
            LocalDate saleDate = sale.getSaleDate().toLocalDate();
            DailySalesData dailyData = dailySalesMap.getOrDefault(saleDate, new DailySalesData(saleDate));
            dailyData.addSale(sale.getTotalTtc() != null ? sale.getTotalTtc() : BigDecimal.ZERO);
            dailySalesMap.put(saleDate, dailyData);
        }

        report.setTotalRevenue(totalRevenue);
        report.setTotalHt(totalHt);
        report.setTotalTva(totalTva);
        report.setTotalProfit(totalProfit);
        report.setTotalItems(totalItems);

        // Average order value
        if (sales.size() > 0) {
            BigDecimal averageOrderValue = totalRevenue.divide(
                    BigDecimal.valueOf(sales.size()), 3, RoundingMode.HALF_UP);
            report.setAverageOrderValue(averageOrderValue);
        } else {
            report.setAverageOrderValue(BigDecimal.ZERO);
        }

        // Top products
        List<ProductSalesDTO> topProducts = productSalesMap.values().stream()
                .sorted((a, b) -> b.getTotalRevenue().compareTo(a.getTotalRevenue()))
                .limit(10)
                .map(data -> {
                    ProductSalesDTO dto = new ProductSalesDTO();
                    dto.setProductId(data.getProductId());
                    dto.setProductName(data.getProductName());
                    dto.setQuantitySold(data.getQuantitySold());
                    dto.setTotalRevenue(data.getTotalRevenue());
                    dto.setTotalProfit(data.getTotalProfit());

                    // Calculate profit margin
                    if (data.getTotalRevenue().compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal margin = data.getTotalProfit()
                                .divide(data.getTotalRevenue(), 4, RoundingMode.HALF_UP)
                                .multiply(BigDecimal.valueOf(100));
                        dto.setProfitMargin(margin);
                    } else {
                        dto.setProfitMargin(BigDecimal.ZERO);
                    }

                    return dto;
                })
                .collect(Collectors.toList());
        report.setTopProducts(topProducts);

        // VAT breakdown
        List<VatReportDTO> vatBreakdown = vatDataMap.values().stream()
                .sorted(Comparator.comparing(VatData::getVatRate))
                .map(data -> {
                    VatReportDTO dto = new VatReportDTO();
                    dto.setVatRate(data.getVatRate());
                    dto.setBaseAmount(data.getBaseAmount());
                    dto.setVatAmount(data.getVatAmount());
                    dto.setTotalAmount(data.getBaseAmount().add(data.getVatAmount()));
                    dto.setTransactionCount(data.getTransactionCount());
                    return dto;
                })
                .collect(Collectors.toList());
        report.setVatBreakdown(vatBreakdown);

        // Daily sales
        List<DailySalesDTO> dailySales = dailySalesMap.values().stream()
                .map(data -> {
                    DailySalesDTO dto = new DailySalesDTO();
                    dto.setDate(data.getDate());
                    dto.setRevenue(data.getRevenue());
                    dto.setSalesCount(data.getSalesCount());
                    return dto;
                })
                .collect(Collectors.toList());
        report.setDailySales(dailySales);

        return report;
    }

    // Helper classes for data aggregation
    private static class ProductSalesData {

        private final Long productId;
        private final String productName;
        private int quantitySold = 0;
        private BigDecimal totalRevenue = BigDecimal.ZERO;
        private BigDecimal totalProfit = BigDecimal.ZERO;

        public ProductSalesData(Long productId, String productName) {
            this.productId = productId;
            this.productName = productName;
        }

        public void addSale(int quantity, BigDecimal revenue, BigDecimal profit) {
            this.quantitySold += quantity;
            this.totalRevenue = this.totalRevenue.add(revenue);
            this.totalProfit = this.totalProfit.add(profit);
        }

        public Long getProductId() {
            return productId;
        }

        public String getProductName() {
            return productName;
        }

        public int getQuantitySold() {
            return quantitySold;
        }

        public BigDecimal getTotalRevenue() {
            return totalRevenue;
        }

        public BigDecimal getTotalProfit() {
            return totalProfit;
        }
    }

    private static class VatData {

        private final BigDecimal vatRate;
        private BigDecimal baseAmount = BigDecimal.ZERO;
        private BigDecimal vatAmount = BigDecimal.ZERO;
        private int transactionCount = 0;

        public VatData(BigDecimal vatRate) {
            this.vatRate = vatRate;
        }

        public void addTransaction(BigDecimal base, BigDecimal vat) {
            this.baseAmount = this.baseAmount.add(base != null ? base : BigDecimal.ZERO);
            this.vatAmount = this.vatAmount.add(vat != null ? vat : BigDecimal.ZERO);
            this.transactionCount++;
        }

        public BigDecimal getVatRate() {
            return vatRate;
        }

        public BigDecimal getBaseAmount() {
            return baseAmount;
        }

        public BigDecimal getVatAmount() {
            return vatAmount;
        }

        public int getTransactionCount() {
            return transactionCount;
        }
    }

    private static class DailySalesData {

        private final LocalDate date;
        private BigDecimal revenue = BigDecimal.ZERO;
        private int salesCount = 0;

        public DailySalesData(LocalDate date) {
            this.date = date;
        }

        public void addSale(BigDecimal amount) {
            this.revenue = this.revenue.add(amount);
            this.salesCount++;
        }

        public LocalDate getDate() {
            return date;
        }

        public BigDecimal getRevenue() {
            return revenue;
        }

        public int getSalesCount() {
            return salesCount;
        }
    }
}
