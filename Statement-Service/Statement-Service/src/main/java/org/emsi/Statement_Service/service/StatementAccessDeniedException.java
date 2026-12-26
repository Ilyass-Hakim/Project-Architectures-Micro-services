package org.emsi.Statement_Service.service;

public class StatementAccessDeniedException extends RuntimeException {

    public StatementAccessDeniedException(Long id) {
        super("Statement %d belongs to another customer".formatted(id));
    }
}
