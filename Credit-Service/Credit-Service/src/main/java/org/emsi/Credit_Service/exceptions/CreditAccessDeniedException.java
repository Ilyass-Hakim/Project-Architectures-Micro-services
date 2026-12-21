package org.emsi.Credit_Service.exceptions;

public class CreditAccessDeniedException extends RuntimeException {

    public CreditAccessDeniedException(String reference) {
        super("Credit request %s belongs to another customer".formatted(reference));
    }
}
