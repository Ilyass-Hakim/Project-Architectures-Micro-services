package org.emsi.Statement_Service.web;

import org.emsi.Statement_Service.service.CustomerServiceUnavailableException;
import org.emsi.Statement_Service.service.NoLinkedCustomerException;
import org.emsi.Statement_Service.service.StatementAccessDeniedException;
import org.emsi.Statement_Service.service.StatementGenerationException;
import org.emsi.Statement_Service.service.StatementNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class RestExceptionHandler {

    @ExceptionHandler(StatementNotFoundException.class)
    public ProblemDetail handleNotFound(StatementNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler({NoLinkedCustomerException.class, StatementAccessDeniedException.class})
    public ProblemDetail handleForbidden(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler({StatementGenerationException.class, CustomerServiceUnavailableException.class})
    public ProblemDetail handleUnavailable(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }
}
