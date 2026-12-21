package org.emsi.EBank_Service.service;

import java.util.List;

import org.emsi.EBank_Service.dto.OperationRequestDTO;
import org.emsi.EBank_Service.dto.OperationResponseDTO;
import org.emsi.EBank_Service.entities.AccountOperation;
import org.emsi.EBank_Service.entities.BankAccount;
import org.emsi.EBank_Service.enums.OperationType;
import org.emsi.EBank_Service.events.OperationEvent;
import org.emsi.EBank_Service.exceptions.BankAccountNotFoundException;
import org.emsi.EBank_Service.exceptions.InsufficientBalanceException;
import org.emsi.EBank_Service.mappers.AccountOperationMapper;
import org.emsi.EBank_Service.repository.AccountOperationRepository;
import org.emsi.EBank_Service.repository.BankAccountRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AccountOperationServiceImpl implements AccountOperationService {

    private final BankAccountRepository bankAccountRepository;
    private final AccountOperationRepository operationRepository;
    private final AccountOperationMapper mapper;
    private final ApplicationEventPublisher eventPublisher;

    public AccountOperationServiceImpl(BankAccountRepository bankAccountRepository,
                                       AccountOperationRepository operationRepository,
                                       AccountOperationMapper mapper,
                                       ApplicationEventPublisher eventPublisher) {
        this.bankAccountRepository = bankAccountRepository;
        this.operationRepository = operationRepository;
        this.mapper = mapper;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public OperationResponseDTO addOperation(String accountId, OperationRequestDTO request) {
        BankAccount account = getAccount(accountId);
        double amount = request.getAmount();
        if (request.getType() == OperationType.DEBIT && account.getBalance() < amount)
            throw new InsufficientBalanceException(accountId);
        account.setBalance(request.getType() == OperationType.CREDIT
                ? account.getBalance() + amount
                : account.getBalance() - amount);
        bankAccountRepository.save(account);

        AccountOperation operation = operationRepository.save(AccountOperation.builder()
                .accountId(accountId)
                .type(request.getType())
                .amount(amount)
                .balanceAfter(account.getBalance())
                .description(request.getDescription())
                .build());

        eventPublisher.publishEvent(new OperationEvent(operation.getId(), accountId, account.getCustomerId(),
                operation.getType(), operation.getAmount(), account.getCurrency(),
                operation.getBalanceAfter(), operation.getOperationDate()));
        return mapper.toResponse(operation);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OperationResponseDTO> findOperations(String accountId) {
        getAccount(accountId);
        return operationRepository.findByAccountIdOrderByOperationDateDesc(accountId).stream()
                .map(mapper::toResponse).toList();
    }

    private BankAccount getAccount(String accountId) {
        return bankAccountRepository.findById(accountId)
                .orElseThrow(() -> new BankAccountNotFoundException(accountId));
    }
}
