package org.emsi.Statement_Service.service;

import java.time.YearMonth;

public class StatementGenerationException extends RuntimeException {

    public StatementGenerationException(YearMonth period, Throwable cause) {
        super("Statements for %s could not be generated".formatted(period), cause);
    }
}
