package org.emsi.Credit_Service.exceptions;

public class CreditRequestNotFoundException extends RuntimeException {

    public CreditRequestNotFoundException(String reference) {
        super("Credit request %s not found".formatted(reference));
    }
}
