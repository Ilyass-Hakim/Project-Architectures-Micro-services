package org.emsi.Statement_Service.model;

public record BankAccount(String id, Double balance, String currency, Long customerId) {
}
