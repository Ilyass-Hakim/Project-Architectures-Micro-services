package org.emsi.Credit_Service.exceptions;

public class CustomerServiceUnavailableException extends RuntimeException {

    public CustomerServiceUnavailableException() {
        super("Customer-Service is unavailable, please retry later");
    }
}
