package org.emsi.Statement_Service.clients;

import java.util.List;

import org.emsi.Statement_Service.model.BankAccount;
import org.emsi.Statement_Service.model.Operation;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "ebank-service", url = "${ebank-service.url:}")
public interface EBankRestClient {

    @GetMapping("/api/bankAccounts")
    List<BankAccount> findAllAccounts();

    @GetMapping("/api/bankAccounts/customer/{customerId}")
    List<BankAccount> findAccountsByCustomer(@PathVariable Long customerId);

    @GetMapping("/api/bankAccounts/{accountId}/operations")
    List<Operation> findOperations(@PathVariable String accountId);
}
