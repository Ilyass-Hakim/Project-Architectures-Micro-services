package org.emsi.Credit_Service.exceptions;

public class CreditAlreadyDecidedException extends RuntimeException {

    public CreditAlreadyDecidedException(String reference) {
        super("Credit request %s has already been decided".formatted(reference));
    }
}
