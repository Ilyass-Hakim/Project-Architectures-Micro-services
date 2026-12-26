package org.emsi.Statement_Service.service;

public class CustomerServiceUnavailableException extends RuntimeException {

    public CustomerServiceUnavailableException() {
        super("Customer-Service is unavailable, please retry later");
    }
}
