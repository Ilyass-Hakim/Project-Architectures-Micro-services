package org.emsi.Credit_Service.exceptions;

public class TelegramNotLinkedException extends RuntimeException {

    public TelegramNotLinkedException() {
        super("This Telegram account is not linked to an E-Bank customer. Generate a link code from your E-Bank space.");
    }
}
