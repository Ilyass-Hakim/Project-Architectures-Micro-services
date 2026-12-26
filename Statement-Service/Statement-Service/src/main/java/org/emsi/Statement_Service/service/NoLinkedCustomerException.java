package org.emsi.Statement_Service.service;

public class NoLinkedCustomerException extends RuntimeException {

    public NoLinkedCustomerException() {
        super("No E-Bank customer is linked to this account");
    }
}
