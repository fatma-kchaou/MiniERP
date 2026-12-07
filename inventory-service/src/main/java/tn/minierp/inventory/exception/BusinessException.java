package tn.minierp.inventory.exception;

import org.springframework.http.HttpStatus;

/** Erreur métier : conflit (409) ou règle non respectée (422). */
public class BusinessException extends RuntimeException {
    private final HttpStatus status;

    public BusinessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
