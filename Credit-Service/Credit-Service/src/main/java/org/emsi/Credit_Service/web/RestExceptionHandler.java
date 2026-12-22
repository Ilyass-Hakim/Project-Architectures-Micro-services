package org.emsi.Credit_Service.web;

import org.emsi.Credit_Service.exceptions.CreditAccessDeniedException;
import org.emsi.Credit_Service.exceptions.CreditAlreadyDecidedException;
import org.emsi.Credit_Service.exceptions.CreditRequestNotFoundException;
import org.emsi.Credit_Service.exceptions.CustomerNotFoundException;
import org.emsi.Credit_Service.exceptions.CustomerServiceUnavailableException;
import org.emsi.Credit_Service.exceptions.InvalidDecisionException;
import org.emsi.Credit_Service.exceptions.InvalidLinkCodeException;
import org.emsi.Credit_Service.exceptions.NoLinkedCustomerException;
import org.emsi.Credit_Service.exceptions.TelegramNotLinkedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class RestExceptionHandler {

    @ExceptionHandler({CreditRequestNotFoundException.class, CustomerNotFoundException.class})
    public ProblemDetail handleNotFound(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(CreditAlreadyDecidedException.class)
    public ProblemDetail handleAlreadyDecided(CreditAlreadyDecidedException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler({InvalidDecisionException.class, InvalidLinkCodeException.class})
    public ProblemDetail handleBadRequest(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(CustomerServiceUnavailableException.class)
    public ProblemDetail handleCustomerServiceDown(CustomerServiceUnavailableException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    @ExceptionHandler({NoLinkedCustomerException.class, CreditAccessDeniedException.class,
            TelegramNotLinkedException.class})
    public ProblemDetail handleForbidden(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
    }
}
