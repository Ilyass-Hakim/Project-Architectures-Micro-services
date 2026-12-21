package org.emsi.Customer_Service.service;

import java.util.List;

import org.emsi.Customer_Service.dto.CustomerRequestDTO;
import org.emsi.Customer_Service.dto.CustomerResponseDTO;

public interface CustomerService {
    List<CustomerResponseDTO> findAll();
    CustomerResponseDTO findById(Long id);
    CustomerResponseDTO findByEmail(String email);
    List<CustomerResponseDTO> searchByName(String keyword);
    CustomerResponseDTO create(CustomerRequestDTO request);
    CustomerResponseDTO update(Long id, CustomerRequestDTO request);
    void delete(Long id);
}
