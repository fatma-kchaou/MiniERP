package tn.minierp.sales.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.sales.domain.CompanySettings;
import tn.minierp.sales.dto.CompanyDtos.CompanyRequest;
import tn.minierp.sales.dto.CompanyDtos.CompanyResponse;
import tn.minierp.sales.repository.CompanySettingsRepository;

import java.time.Instant;

/**
 * Informations de l'entreprise stockées dans erp_sales. Au premier démarrage, elles sont créées
 * à partir des variables COMPANY_* du fichier .env ; ensuite, seule la page « Entreprise » (ADMIN) les modifie.
 */
@Service
@Transactional
public class CompanyService {

    private static final Logger log = LoggerFactory.getLogger(CompanyService.class);

    private final CompanySettingsRepository repository;
    private final CompanySettings defaults = new CompanySettings();

    public CompanyService(CompanySettingsRepository repository,
                          @Value("${COMPANY_NAME:MiniERP Cloud}") String name,
                          @Value("${COMPANY_ADDRESS:Sfax, Tunisie}") String address,
                          @Value("${COMPANY_FISCAL_NUMBER:1234567A/M/A/000}") String fiscalNumber,
                          @Value("${COMPANY_TRADE_REGISTER:}") String tradeRegister,
                          @Value("${COMPANY_CAPITAL:}") String capital,
                          @Value("${COMPANY_PHONE:}") String phone,
                          @Value("${COMPANY_EMAIL:contact@minierp.tn}") String email) {
        this.repository = repository;
        defaults.setName(name);
        defaults.setAddress(address);
        defaults.setFiscalNumber(fiscalNumber);
        defaults.setTradeRegister(tradeRegister);
        defaults.setCapital(capital);
        defaults.setPhone(phone);
        defaults.setEmail(email);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void seed() {
        if (!repository.existsById(CompanySettings.SINGLETON_ID)) {
            defaults.setUpdatedAt(Instant.now());
            defaults.setUpdatedBy("configuration (.env)");
            repository.save(defaults);
            log.info("Informations de l'entreprise initialisées depuis la configuration");
        }
    }

    @Transactional(readOnly = true)
    public CompanyResponse get() {
        return toResponse(current());
    }

    /** Matricule fiscal utilisé pour les déclarations SOAP. */
    @Transactional(readOnly = true)
    public String fiscalNumber() {
        return current().getFiscalNumber();
    }

    public CompanyResponse update(CompanyRequest req, String adminEmail) {
        CompanySettings c = repository.findById(CompanySettings.SINGLETON_ID).orElseGet(CompanySettings::new);
        c.setName(req.name().trim());
        c.setAddress(blankToNull(req.address()));
        c.setFiscalNumber(req.fiscalNumber().trim());
        c.setTradeRegister(blankToNull(req.tradeRegister()));
        c.setCapital(blankToNull(req.capital()));
        c.setPhone(blankToNull(req.phone()));
        c.setEmail(blankToNull(req.email()));
        c.setUpdatedAt(Instant.now());
        c.setUpdatedBy(adminEmail);
        return toResponse(repository.save(c));
    }

    private CompanySettings current() {
        return repository.findById(CompanySettings.SINGLETON_ID).orElse(defaults);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static CompanyResponse toResponse(CompanySettings c) {
        return new CompanyResponse(c.getName(), c.getAddress(), c.getFiscalNumber(), c.getTradeRegister(),
                c.getCapital(), c.getPhone(), c.getEmail(), c.getUpdatedAt(), c.getUpdatedBy());
    }
}
