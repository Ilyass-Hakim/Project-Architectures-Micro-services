package org.emsi.EBank_Service.security;

public class NoLinkedCustomerException extends RuntimeException {

    public NoLinkedCustomerException() {
        super("Aucun client E-Bank n'est rattaché à ce compte utilisateur.");
    }
}
