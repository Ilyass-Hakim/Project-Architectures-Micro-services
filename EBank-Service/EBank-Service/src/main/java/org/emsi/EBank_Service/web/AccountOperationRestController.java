package org.emsi.EBank_Service.web;

import java.util.List;

import org.emsi.EBank_Service.dto.OperationRequestDTO;
import org.emsi.EBank_Service.dto.OperationResponseDTO;
import org.emsi.EBank_Service.service.AccountOperationService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/bankAccounts/{accountId}/operations")
public class AccountOperationRestController {

    private final AccountOperationService operationService;

    public AccountOperationRestController(AccountOperationService operationService) {
        this.operationService = operationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OperationResponseDTO addOperation(@PathVariable String accountId,
                                             @Valid @RequestBody OperationRequestDTO request) {
        return operationService.addOperation(accountId, request);
    }

    @GetMapping
    public List<OperationResponseDTO> findOperations(@PathVariable String accountId) {
        return operationService.findOperations(accountId);
    }
}
