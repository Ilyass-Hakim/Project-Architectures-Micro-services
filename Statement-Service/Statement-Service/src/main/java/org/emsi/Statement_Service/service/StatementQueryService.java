package org.emsi.Statement_Service.service;

import java.util.List;

import org.emsi.Statement_Service.dto.StatementDTO;
import org.emsi.Statement_Service.repository.BankStatementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StatementQueryService {

    private final BankStatementRepository repository;

    public StatementQueryService(BankStatementRepository repository) {
        this.repository = repository;
    }

    public List<StatementDTO> findAll(String period) {
        var statements = period == null || period.isBlank()
                ? repository.findAllByOrderByPeriodDescAccountIdAsc()
                : repository.findByPeriodOrderByAccountId(period);
        return statements.stream().map(StatementDTO::of).toList();
    }

    public List<StatementDTO> findByCustomer(Long customerId) {
        return repository.findByCustomerIdOrderByPeriodDesc(customerId).stream().map(StatementDTO::of).toList();
    }

    public StatementDTO findById(Long id) {
        return repository.findById(id).map(StatementDTO::of).orElseThrow(() -> new StatementNotFoundException(id));
    }
}
