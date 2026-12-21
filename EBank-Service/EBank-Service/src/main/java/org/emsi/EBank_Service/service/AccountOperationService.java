package org.emsi.EBank_Service.service;

import java.util.List;

import org.emsi.EBank_Service.dto.OperationRequestDTO;
import org.emsi.EBank_Service.dto.OperationResponseDTO;

public interface AccountOperationService {
    OperationResponseDTO addOperation(String accountId, OperationRequestDTO request);
    List<OperationResponseDTO> findOperations(String accountId);
}
