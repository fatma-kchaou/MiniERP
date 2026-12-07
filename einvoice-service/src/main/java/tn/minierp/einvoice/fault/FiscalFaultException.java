package tn.minierp.einvoice.fault;

/**
 * Erreur fiscale renvoyée au client sous forme de SOAP Fault.
 * Le détail du Fault contient l'élément ErreurFiscale (code + message) défini dans einvoice.xsd.
 */
public class FiscalFaultException extends RuntimeException {

    public enum Code { MATRICULE_INVALIDE, MONTANT_NEGATIF, DEJA_DECLAREE, INCONNUE }

    private final Code code;

    public FiscalFaultException(Code code, String message) {
        super(message);
        this.code = code;
    }

    public Code getCode() {
        return code;
    }
}
