package com.app.erp.adapter.rest;

import com.app.erp.usecase.dto.SalesReportDTO;
import com.app.erp.usecase.service.SalesAnalyticsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/analytics")
@CrossOrigin(origins = "*")
public class SalesAnalyticsController {

    private final SalesAnalyticsService analyticsService;

    public SalesAnalyticsController(SalesAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/daily")
    public SalesReportDTO getDailyReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate reportDate = date != null ? date : LocalDate.now();
        return analyticsService.getDailyReport(reportDate);
    }

    @GetMapping("/weekly")
    public SalesReportDTO getWeeklyReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        LocalDate reportEndDate = endDate != null ? endDate : LocalDate.now();
        return analyticsService.getWeeklyReport(reportEndDate);
    }

    @GetMapping("/monthly")
    public SalesReportDTO getMonthlyReport(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        LocalDate now = LocalDate.now();
        int reportYear = year != null ? year : now.getYear();
        int reportMonth = month != null ? month : now.getMonthValue();
        return analyticsService.getMonthlyReport(reportYear, reportMonth);
    }

    @GetMapping("/custom")
    public SalesReportDTO getCustomRangeReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return analyticsService.getCustomRangeReport(startDate, endDate);
    }
}
