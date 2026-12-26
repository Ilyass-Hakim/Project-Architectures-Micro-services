package org.emsi.EBank_Service.repository;

import java.util.List;
import java.util.Optional;

import org.emsi.EBank_Service.entities.BankAccount;
import org.emsi.EBank_Service.enums.AccountType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;
import org.springframework.data.rest.core.annotation.RestResource;

import jakarta.persistence.LockModeType;

@RepositoryRestResource(path = "bankAccounts", collectionResourceRel = "bankAccounts")
public interface BankAccountRepository extends JpaRepository<BankAccount, String> {

    @RestResource(path = "byType")
    List<BankAccount> findByType(@Param("type") AccountType type);

    @RestResource(path = "byCustomer")
    List<BankAccount> findByCustomerId(@Param("customerId") Long customerId);

    @RestResource(exported = false)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select account from BankAccount account where account.id = :id")
    Optional<BankAccount> findForUpdate(@Param("id") String id);
}
