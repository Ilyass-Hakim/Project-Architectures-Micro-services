package org.emsi.Statement_Service.model;

import java.util.List;

public record AccountActivity(BankAccount account, List<Operation> operations) {
}
