package tn.minierp.sales.client;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.springframework.http.HttpStatus;
import tn.minierp.sales.exception.BusinessException;

/** Traduit une erreur gRPC en erreur HTTP compréhensible pour le client REST. */
public final class RemoteServiceException {

    private RemoteServiceException() {
    }

    public static BusinessException from(StatusRuntimeException e, String service) {
        Status.Code code = e.getStatus().getCode();
        String detail = e.getStatus().getDescription();
        return switch (code) {
            case NOT_FOUND -> new BusinessException(HttpStatus.NOT_FOUND, detail);
            case FAILED_PRECONDITION -> new BusinessException(HttpStatus.CONFLICT, detail);
            case INVALID_ARGUMENT -> new BusinessException(HttpStatus.BAD_REQUEST, detail);
            case DEADLINE_EXCEEDED -> new BusinessException(HttpStatus.GATEWAY_TIMEOUT,
                    service + " n'a pas répondu à temps (deadline dépassée)");
            case UNAVAILABLE -> new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, service + " est indisponible");
            default -> new BusinessException(HttpStatus.BAD_GATEWAY, service + " : " + code + " " + detail);
        };
    }
}
