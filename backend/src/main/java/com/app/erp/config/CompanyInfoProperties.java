package com.app.erp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "company")
public class CompanyInfoProperties {

    private String name;
    private String address;
    private String nif; // Matricule fiscal
    private String rc;  // Registre de commerce
    private String capital;
    private String phone;
    private String email;

    // Getters
    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getNif() {
        return nif;
    }

    public String getRc() {
        return rc;
    }

    public String getCapital() {
        return capital;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    // Setters (required for Spring Boot property binding)
    public void setName(String name) {
        this.name = name;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public void setNif(String nif) {
        this.nif = nif;
    }

    public void setRc(String rc) {
        this.rc = rc;
    }

    public void setCapital(String capital) {
        this.capital = capital;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
