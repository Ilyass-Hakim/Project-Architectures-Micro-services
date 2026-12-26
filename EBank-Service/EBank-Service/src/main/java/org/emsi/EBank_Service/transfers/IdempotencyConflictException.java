package org.emsi.EBank_Service.transfers;

public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException() {
        super("Cette clé d'idempotence a déjà servi pour un autre virement.");
    }
}
