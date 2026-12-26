package org.emsi.EBank_Service.transfers;

import org.emsi.EBank_Service.exceptions.BankAccountNotFoundException;
import org.emsi.EBank_Service.exceptions.CustomerServiceUnavailableException;
import org.emsi.EBank_Service.security.NoLinkedCustomerException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = TransferRestController.class)
public class TransferExceptionHandler {

    @ExceptionHandler(TransferRejectedException.class)
    public ProblemDetail rejected(TransferRejectedException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ProblemDetail missingHeader(MissingRequestHeaderException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "L'en-tête Idempotency-Key est obligatoire.");
    }

    @ExceptionHandler(BankAccountNotFoundException.class)
    public ProblemDetail accountNotFound(BankAccountNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Compte introuvable. Vérifiez le numéro du compte.");
    }

    @ExceptionHandler({TransferForbiddenException.class, NoLinkedCustomerException.class})
    public ProblemDetail forbidden(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler({IdempotencyConflictException.class, DataIntegrityViolationException.class})
    public ProblemDetail conflict(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                ex instanceof IdempotencyConflictException ? ex.getMessage() : "Ce virement est déjà en cours de traitement.");
    }

    @ExceptionHandler(CustomerServiceUnavailableException.class)
    public ProblemDetail unavailable(CustomerServiceUnavailableException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "Service momentanément indisponible. Réessayez plus tard.");
    }
}
