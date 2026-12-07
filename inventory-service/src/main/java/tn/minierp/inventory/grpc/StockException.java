package tn.minierp.inventory.grpc;

import io.grpc.Status;

/** Erreur métier du stock, traduite en code de statut gRPC (NOT_FOUND, FAILED_PRECONDITION, INVALID_ARGUMENT). */
public class StockException extends RuntimeException {
    private final Status.Code code;

    public StockException(Status.Code code, String message) {
        super(message);
        this.code = code;
    }

    public Status toStatus() {
        return Status.fromCode(code).withDescription(getMessage());
    }
}
