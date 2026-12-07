package tn.minierp.auth.domain;

/** Rôles repris du monolithe miniERP. */
public enum Role {
    ADMIN, MANAGER, CASHIER,
    /** Client de la boutique en ligne : n'a accès qu'au catalogue et à ses commandes. */
    CUSTOMER
}
