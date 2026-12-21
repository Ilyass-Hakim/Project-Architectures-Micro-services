package org.emsi.Credit_Service.service;

import java.time.LocalDate;
import java.util.List;

import org.emsi.Credit_Service.dto.CreditRequestDTO;
import org.emsi.Credit_Service.dto.CreditResponseDTO;
import org.emsi.Credit_Service.dto.CreditStatsDTO;
import org.emsi.Credit_Service.dto.DecisionDTO;
import org.emsi.Credit_Service.enums.Channel;
import org.emsi.Credit_Service.enums.CreditStatus;

public interface CreditRequestService {
    CreditResponseDTO submit(Long customerId, CreditRequestDTO request, Channel channel);
    CreditResponseDTO findByReference(String reference);
    CreditResponseDTO findByReferenceForCustomer(String reference, Long customerId);
    List<CreditResponseDTO> findByCustomer(Long customerId);
    List<CreditResponseDTO> search(CreditStatus status, LocalDate from, LocalDate to);
    CreditResponseDTO decide(String reference, DecisionDTO decision);
    CreditStatsDTO stats(LocalDate from, LocalDate to);
}
