package org.emsi.Credit_Service.repository;

import java.util.List;
import java.util.Optional;

import org.emsi.Credit_Service.entities.CreditRequest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CreditRequestRepository extends JpaRepository<CreditRequest, Long> {

    Optional<CreditRequest> findByReference(String reference);

    boolean existsByReference(String reference);

    List<CreditRequest> findByCustomerIdOrderBySubmittedAtDesc(Long customerId);

    List<CreditRequest> findAllByOrderBySubmittedAtDesc();
}
