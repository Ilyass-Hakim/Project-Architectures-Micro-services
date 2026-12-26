package org.emsi.Statement_Service.repository;

import java.util.List;
import java.util.Optional;

import org.emsi.Statement_Service.entities.BankStatement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BankStatementRepository extends JpaRepository<BankStatement, Long> {

    Optional<BankStatement> findByAccountIdAndPeriod(String accountId, String period);

    List<BankStatement> findByPeriodOrderByAccountId(String period);

    List<BankStatement> findByCustomerIdOrderByPeriodDesc(Long customerId);

    List<BankStatement> findAllByOrderByPeriodDescAccountIdAsc();
}
