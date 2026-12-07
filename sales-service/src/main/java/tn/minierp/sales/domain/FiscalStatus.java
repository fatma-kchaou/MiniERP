package tn.minierp.sales.domain;

/** État de la déclaration de la facture auprès de la plateforme fiscale (einvoice-service, SOAP). */
public enum FiscalStatus {
    /** Facture acceptée : un numéro de déclaration a été reçu. */
    DECLAREE,
    /** La plateforme a répondu par un SOAP Fault (ex. matricule invalide). */
    REJETEE,
    /** La plateforme ne répondait pas : la vente est enregistrée, la déclaration sera relancée. */
    EN_ATTENTE_DECLARATION
}
