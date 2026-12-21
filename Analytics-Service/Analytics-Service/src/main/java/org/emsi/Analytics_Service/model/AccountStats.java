package org.emsi.Analytics_Service.model;

public record AccountStats(
        String accountId,
        Long customerId,
        String currency,
        long operationsCount,
        long creditCount,
        long debitCount,
        double totalCredit,
        double totalDebit) {

    public static AccountStats empty() {
        return new AccountStats(null, null, null, 0, 0, 0, 0, 0);
    }

    public AccountStats add(OperationEvent event) {
        boolean credit = event.type() == OperationType.CREDIT;
        double amount = event.amount() == null ? 0 : event.amount();
        return new AccountStats(event.accountId(), event.customerId(), event.currency(),
                operationsCount + 1,
                creditCount + (credit ? 1 : 0),
                debitCount + (credit ? 0 : 1),
                totalCredit + (credit ? amount : 0),
                totalDebit + (credit ? 0 : amount));
    }
}
