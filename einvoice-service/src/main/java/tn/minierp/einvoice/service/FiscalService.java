package tn.minierp.einvoice.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.einvoice.domain.Declaration;
import tn.minierp.einvoice.fault.FiscalFaultException;
import tn.minierp.einvoice.fault.FiscalFaultException.Code;
import tn.minierp.einvoice.repository.DeclarationRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Year;
import java.util.regex.Pattern;

/** Règles de la plateforme fiscale simulée. */
@Service
public class FiscalService {

    /** Matricule fiscal tunisien : 7 chiffres + 1 lettre / code TVA / [catégorie] / 3 chiffres. Ex. 1234567A/M/A/000 */
    private static final Pattern MATRICULE = Pattern.compile("\\d{7}[A-Z]/[A-Z]/([A-Z]/)?\\d{3}");

    public record Taxes(BigDecimal ht, BigDecimal vatRate, BigDecimal vat, BigDecimal stamp, BigDecimal ttc) {
    }

    private final DeclarationRepository declarations;
    private final BigDecimal vatRate;
    private final BigDecimal stampDuty;

    public FiscalService(DeclarationRepository declarations,
                         @Value("${FISCAL_VAT_RATE:0.19}") BigDecimal vatRate,
                         @Value("${FISCAL_STAMP_DUTY:1.000}") BigDecimal stampDuty) {
        this.declarations = declarations;
        this.vatRate = vatRate;
        this.stampDuty = stampDuty;
    }

    @Transactional
    public Declaration declare(String sellerTaxId, String clientTaxId, String invoiceNumber, BigDecimal totalHt) {
        checkMatricule(sellerTaxId, "vendeur");
        if (clientTaxId != null && !clientTaxId.isBlank()) {
            checkMatricule(clientTaxId, "client");
        }
        checkAmount(totalHt);
        if (declarations.existsByInvoiceNumber(invoiceNumber)) {
            throw new FiscalFaultException(Code.DEJA_DECLAREE, "La facture " + invoiceNumber + " a déjà été déclarée");
        }
        Declaration d = new Declaration();
        d.setDeclarationNumber("TMP");
        d.setInvoiceNumber(invoiceNumber);
        d.setSellerTaxId(sellerTaxId);
        d.setTotalHt(totalHt);
        d.setStatus("ACCEPTEE");
        Declaration saved = declarations.save(d);
        saved.setDeclarationNumber(String.format("DECL-%d-%06d", Year.now().getValue(), saved.getId()));
        return saved;
    }

    public Taxes computeTaxes(BigDecimal ht) {
        checkAmount(ht);
        BigDecimal base = ht.setScale(3, RoundingMode.HALF_UP);
        BigDecimal vat = base.multiply(vatRate).setScale(3, RoundingMode.HALF_UP);
        BigDecimal stamp = stampDuty.setScale(3, RoundingMode.HALF_UP);
        return new Taxes(base, vatRate, vat, stamp, base.add(vat).add(stamp));
    }

    @Transactional(readOnly = true)
    public Declaration find(String declarationNumber) {
        return declarations.findByDeclarationNumber(declarationNumber).orElseThrow(() ->
                new FiscalFaultException(Code.INCONNUE, "Déclaration inconnue : " + declarationNumber));
    }

    private static void checkMatricule(String value, String who) {
        if (value == null || !MATRICULE.matcher(value).matches()) {
            throw new FiscalFaultException(Code.MATRICULE_INVALIDE,
                    "Matricule fiscal " + who + " invalide : « " + value + " » (attendu par ex. 1234567A/M/A/000)");
        }
    }

    private static void checkAmount(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new FiscalFaultException(Code.MONTANT_NEGATIF, "Le montant ne peut pas être négatif : " + amount);
        }
    }
}
