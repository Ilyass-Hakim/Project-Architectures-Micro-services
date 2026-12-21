package org.emsi.Credit_Service.exceptions;

public class NoLinkedCustomerException extends RuntimeException {

    public NoLinkedCustomerException() {
        super("No E-Bank customer is linked to this account");
    }
}
