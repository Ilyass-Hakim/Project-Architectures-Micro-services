package org.emsi.Statement_Service.clients;

import org.emsi.Statement_Service.model.Customer;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "customer-service", url = "${customer-service.url:}")
public interface CustomerRestClient {

    @GetMapping("/api/customers/by-email")
    Customer findCustomerByEmail(@RequestParam("email") String email);

    @GetMapping("/api/customers/{id}")
    Customer findCustomerById(@PathVariable("id") Long id);
}
