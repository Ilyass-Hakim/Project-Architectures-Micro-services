package org.emsi.EBank_Service.transfers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

@RepositoryRestResource(exported = false)
public interface TransferRepository extends JpaRepository<Transfer, Long> {

    Optional<Transfer> findByInitiatorCustomerIdAndIdempotencyKey(Long initiatorCustomerId, String idempotencyKey);

    @Query("select coalesce(sum(t.amount), 0) from Transfer t where t.initiatorCustomerId = :customerId and t.createdAt >= :since")
    BigDecimal totalSentSince(@Param("customerId") Long customerId, @Param("since") LocalDateTime since);

    @Query("select t from Transfer t where t.sourceAccountId in :accounts or t.destinationAccountId in :accounts order by t.createdAt desc")
    List<Transfer> findInvolving(@Param("accounts") Collection<String> accounts);

    List<Transfer> findAllByOrderByCreatedAtDesc();
}
