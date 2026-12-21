package org.emsi.Customer_Service.exceptions;

public class CustomerEmailNotFoundException extends RuntimeException {

    public CustomerEmailNotFoundException(String email) {
        super("No customer with email %s".formatted(email));
    }
}
