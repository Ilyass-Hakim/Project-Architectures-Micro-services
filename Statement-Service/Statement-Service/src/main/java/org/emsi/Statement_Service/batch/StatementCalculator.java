package org.emsi.Statement_Service.batch;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

import org.emsi.Statement_Service.entities.BankStatement;
import org.emsi.Statement_Service.entities.StatementLine;
import org.emsi.Statement_Service.model.BankAccount;
import org.emsi.Statement_Service.model.Operation;

public final class StatementCalculator {

    private StatementCalculator() {
    }

    public static BankStatement build(BankAccount account, List<Operation> operations, YearMonth period) {
        LocalDateTime start = period.atDay(1).atStartOfDay();
        LocalDateTime end = period.plusMonths(1).atDay(1).atStartOfDay();
        List<Operation> sorted = operations.stream()
                .filter(operation -> operation.operationDate() != null)
                .sorted(Comparator.comparing(Operation::operationDate).thenComparing(Operation::id))
                .toList();
        List<Operation> inPeriod = sorted.stream()
                .filter(operation -> !operation.operationDate().isBefore(start) && operation.operationDate().isBefore(end))
                .toList();

        double opening = balanceAt(sorted, start, account.balance());
        double closing = balanceAt(sorted, end, account.balance());

        BankStatement statement = BankStatement.builder()
                .accountId(account.id())
                .customerId(account.customerId())
                .period(period.toString())
                .currency(account.currency())
                .openingBalance(opening)
                .closingBalance(closing)
                .totalCredit(sum(inPeriod, "CREDIT"))
                .totalDebit(sum(inPeriod, "DEBIT"))
                .operationsCount(inPeriod.size())
                .generatedAt(LocalDateTime.now())
                .build();
        inPeriod.forEach(operation -> statement.addLine(StatementLine.builder()
                .operationDate(operation.operationDate())
                .type(operation.type())
                .amount(operation.amount())
                .balanceAfter(operation.balanceAfter())
                .description(operation.description())
                .build()));
        return statement;
    }

    public static boolean hasActivity(List<Operation> operations, YearMonth period) {
        LocalDateTime start = period.atDay(1).atStartOfDay();
        LocalDateTime end = period.plusMonths(1).atDay(1).atStartOfDay();
        return operations.stream().map(Operation::operationDate)
                .anyMatch(date -> date != null && !date.isBefore(start) && date.isBefore(end));
    }

    static double balanceAt(List<Operation> sorted, LocalDateTime instant, Double currentBalance) {
        Operation lastBefore = null;
        for (Operation operation : sorted) {
            if (operation.operationDate().isBefore(instant)) lastBefore = operation;
            else return lastBefore != null ? lastBefore.balanceAfter() : operation.balanceAfter() - operation.signedAmount();
        }
        if (lastBefore != null) return lastBefore.balanceAfter();
        return currentBalance == null ? 0 : currentBalance;
    }

    private static double sum(List<Operation> operations, String type) {
        return operations.stream().filter(operation -> type.equals(operation.type())).mapToDouble(Operation::amount).sum();
    }
}
