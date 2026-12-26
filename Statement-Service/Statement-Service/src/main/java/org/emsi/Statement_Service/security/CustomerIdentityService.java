package org.emsi.Statement_Service.security;

import org.emsi.Statement_Service.clients.CustomerRestClient;
import org.emsi.Statement_Service.service.CustomerServiceUnavailableException;
import org.emsi.Statement_Service.service.NoLinkedCustomerException;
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
            return customerRestClient.findCustomerByEmail(email).id();
        } catch (FeignException.NotFound e) {
            throw new NoLinkedCustomerException();
        } catch (FeignException e) {
            throw new CustomerServiceUnavailableException();
        }
    }
}
