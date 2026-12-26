package org.emsi.EBank_Service.clients;

import java.util.List;

import org.emsi.EBank_Service.model.Customer;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "customer-service", url = "${customer-service.url:}",
        fallbackFactory = CustomerRestClientFallbackFactory.class)
public interface CustomerRestClient {

    @GetMapping("/api/customers/{id}")
    Customer findCustomerById(@PathVariable("id") Long id);

    @GetMapping("/api/customers")
    List<Customer> allCustomers();

    @GetMapping("/api/customers/by-email")
    Customer findCustomerByEmail(@RequestParam("email") String email);
}
