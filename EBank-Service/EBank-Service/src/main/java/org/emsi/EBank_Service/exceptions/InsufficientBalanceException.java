package org.emsi.EBank_Service.exceptions;

public class InsufficientBalanceException extends RuntimeException {

    public InsufficientBalanceException(String accountId) {
        super("Insufficient balance on account %s".formatted(accountId));
    }
}
