package org.emsi.EBank_Service.repository;

import java.util.List;

import org.emsi.EBank_Service.entities.AccountOperation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

@RepositoryRestResource(exported = false)
public interface AccountOperationRepository extends JpaRepository<AccountOperation, Long> {

    List<AccountOperation> findByAccountIdOrderByOperationDateDesc(String accountId);
}
