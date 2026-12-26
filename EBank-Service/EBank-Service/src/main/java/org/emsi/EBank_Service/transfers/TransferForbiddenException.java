package org.emsi.EBank_Service.transfers;

public class TransferForbiddenException extends RuntimeException {

    public TransferForbiddenException() {
        super("Le compte à débiter ne vous appartient pas.");
    }
}
