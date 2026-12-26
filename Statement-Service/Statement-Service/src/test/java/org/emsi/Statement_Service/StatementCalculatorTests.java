package org.emsi.Statement_Service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import org.emsi.Statement_Service.batch.StatementCalculator;
import org.emsi.Statement_Service.entities.BankStatement;
import org.emsi.Statement_Service.model.BankAccount;
import org.emsi.Statement_Service.model.Operation;
import org.junit.jupiter.api.Test;

class StatementCalculatorTests {

    @Test
    void balancesComeFromOperationsAroundThePeriod() {
        BankAccount account = new BankAccount("acc", 900.0, "MAD", 1L);
        List<Operation> operations = List.of(
                new Operation(1L, "acc", "CREDIT", 400.0, 1400.0, "Virement", LocalDateTime.of(2026, 12, 10, 10, 0)),
                new Operation(2L, "acc", "DEBIT", 500.0, 900.0, "Loyer", LocalDateTime.of(2027, 1, 3, 10, 0)));

        BankStatement statement = StatementCalculator.build(account, operations, YearMonth.of(2026, 12));

        assertThat(statement.getOpeningBalance()).isEqualTo(1000.0);
        assertThat(statement.getClosingBalance()).isEqualTo(1400.0);
        assertThat(statement.getTotalCredit()).isEqualTo(400.0);
        assertThat(statement.getTotalDebit()).isZero();
        assertThat(statement.getOperationsCount()).isEqualTo(1);
    }

    @Test
    void periodWithoutOperationsKeepsTheLastKnownBalance() {
        BankAccount account = new BankAccount("acc", 750.0, "MAD", 1L);
        List<Operation> operations = List.of(
                new Operation(1L, "acc", "CREDIT", 750.0, 750.0, "Ouverture", LocalDateTime.of(2026, 10, 1, 10, 0)));

        BankStatement statement = StatementCalculator.build(account, operations, YearMonth.of(2026, 12));

        assertThat(statement.getOpeningBalance()).isEqualTo(750.0);
        assertThat(statement.getClosingBalance()).isEqualTo(750.0);
        assertThat(statement.getLines()).isEmpty();
    }

    @Test
    void onlyOperationsInsideThePeriodCountAsActivity() {
        List<Operation> operations = List.of(
                new Operation(1L, "acc", "CREDIT", 400.0, 400.0, "Versement", LocalDateTime.of(2026, 11, 30, 23, 59)),
                new Operation(2L, "acc", "DEBIT", 100.0, 300.0, "Retrait", LocalDateTime.of(2027, 1, 1, 0, 0)));

        assertThat(StatementCalculator.hasActivity(operations, YearMonth.of(2026, 12))).isFalse();
        assertThat(StatementCalculator.hasActivity(operations, YearMonth.of(2026, 11))).isTrue();
        assertThat(StatementCalculator.hasActivity(List.of(), YearMonth.of(2026, 12))).isFalse();
    }
}
