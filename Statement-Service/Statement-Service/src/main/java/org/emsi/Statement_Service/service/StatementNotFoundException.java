package org.emsi.Statement_Service.service;

public class StatementNotFoundException extends RuntimeException {

    public StatementNotFoundException(Long id) {
        super("Statement %d not found".formatted(id));
    }
}
