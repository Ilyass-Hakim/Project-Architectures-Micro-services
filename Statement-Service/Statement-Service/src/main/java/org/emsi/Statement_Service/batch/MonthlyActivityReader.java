package org.emsi.Statement_Service.batch;

import java.time.YearMonth;
import java.util.Iterator;
import java.util.List;

import org.emsi.Statement_Service.clients.EBankRestClient;
import org.emsi.Statement_Service.model.AccountActivity;
import org.emsi.Statement_Service.model.BankAccount;
import org.emsi.Statement_Service.model.Operation;
import org.springframework.batch.infrastructure.item.ItemReader;

public class MonthlyActivityReader implements ItemReader<AccountActivity> {

    private final EBankRestClient ebank;
    private final YearMonth period;
    private Iterator<BankAccount> accounts;

    public MonthlyActivityReader(EBankRestClient ebank, YearMonth period) {
        this.ebank = ebank;
        this.period = period;
    }

    @Override
    public AccountActivity read() {
        if (accounts == null) accounts = ebank.findAllAccounts().iterator();
        while (accounts.hasNext()) {
            BankAccount account = accounts.next();
            List<Operation> operations = ebank.findOperations(account.id());
            if (StatementCalculator.hasActivity(operations, period)) return new AccountActivity(account, operations);
        }
        return null;
    }
}
