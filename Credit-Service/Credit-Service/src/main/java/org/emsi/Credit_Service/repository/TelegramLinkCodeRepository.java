package org.emsi.Credit_Service.repository;

import org.emsi.Credit_Service.entities.TelegramLinkCode;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TelegramLinkCodeRepository extends JpaRepository<TelegramLinkCode, String> {

    void deleteByCustomerId(Long customerId);
}
