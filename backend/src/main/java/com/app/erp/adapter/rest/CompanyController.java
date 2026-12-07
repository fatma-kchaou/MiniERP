package com.app.erp.adapter.rest;

import com.app.erp.config.CompanyInfoProperties;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/company")
@CrossOrigin(origins = "*")
public class CompanyController {

    private final CompanyInfoProperties companyInfo;

    public CompanyController(CompanyInfoProperties companyInfo) {
        this.companyInfo = companyInfo;
    }

    @GetMapping("/info")
    public CompanyInfoProperties getCompanyInfo() {
        return companyInfo;
    }
}
