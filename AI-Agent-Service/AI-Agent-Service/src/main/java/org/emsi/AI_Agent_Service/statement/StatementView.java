package org.emsi.AI_Agent_Service.statement;

import java.util.List;

public record StatementView(String accountId, String period, String currency, double openingBalance,
                            double closingBalance, double totalCredit, double totalDebit, int operationsCount,
                            List<Line> lines) {

    public record Line(String operationDate, String type, double amount, double balanceAfter, String description) {
    }
}
