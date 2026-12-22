package org.emsi.Credit_Service.exceptions;

public class InvalidLinkCodeException extends RuntimeException {

    public InvalidLinkCodeException() {
        super("This link code is invalid or has expired. Generate a new one from your E-Bank space.");
    }
}
