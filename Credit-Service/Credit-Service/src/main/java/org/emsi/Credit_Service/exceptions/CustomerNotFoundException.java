package org.emsi.Credit_Service.exceptions;

public class CustomerNotFoundException extends RuntimeException {

    public CustomerNotFoundException(Long customerId) {
        super("Customer %d does not exist".formatted(customerId));
    }
}
