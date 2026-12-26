package org.emsi.Statement_Service.dto;

import java.time.LocalDateTime;
import java.util.List;

import org.emsi.Statement_Service.entities.BankStatement;

public record StatementDTO(Long id, String accountId, Long customerId, String period, String currency,
                           double openingBalance, double closingBalance, double totalCredit, double totalDebit,
                           int operationsCount, LocalDateTime generatedAt, List<StatementLineDTO> lines) {

    public static StatementDTO of(BankStatement statement) {
        return new StatementDTO(statement.getId(), statement.getAccountId(), statement.getCustomerId(),
                statement.getPeriod(), statement.getCurrency(), statement.getOpeningBalance(),
                statement.getClosingBalance(), statement.getTotalCredit(), statement.getTotalDebit(),
                statement.getOperationsCount(), statement.getGeneratedAt(),
                statement.getLines().stream()
                        .map(line -> new StatementLineDTO(line.getOperationDate(), line.getType(), line.getAmount(),
                                line.getBalanceAfter(), line.getDescription()))
                        .toList());
    }
}
