package org.emsi.Credit_Service.repository;

import java.util.Optional;

import org.emsi.Credit_Service.entities.TelegramLink;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TelegramLinkRepository extends JpaRepository<TelegramLink, Long> {

    Optional<TelegramLink> findByChatId(String chatId);

    Optional<TelegramLink> findByCustomerId(Long customerId);
}
