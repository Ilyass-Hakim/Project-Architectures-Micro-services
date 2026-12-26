package org.emsi.EBank_Service.security;

import org.emsi.EBank_Service.clients.CustomerRestClient;
import org.emsi.EBank_Service.exceptions.CustomerServiceUnavailableException;
import org.emsi.EBank_Service.model.Customer;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import feign.FeignException;

@Service
public class CustomerIdentityService {

    private final CustomerRestClient customerRestClient;

    public CustomerIdentityService(CustomerRestClient customerRestClient) {
        this.customerRestClient = customerRestClient;
    }

    public Long customerId(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email == null || email.isBlank()) throw new NoLinkedCustomerException();
        try {
            Customer customer = customerRestClient.findCustomerByEmail(email);
            if (customer == null || customer.getId() == null || customer.isUnavailable()) throw new CustomerServiceUnavailableException();
            return customer.getId();
        } catch (FeignException.NotFound e) {
            throw new NoLinkedCustomerException();
        } catch (FeignException e) {
            throw new CustomerServiceUnavailableException();
        }
    }
}
