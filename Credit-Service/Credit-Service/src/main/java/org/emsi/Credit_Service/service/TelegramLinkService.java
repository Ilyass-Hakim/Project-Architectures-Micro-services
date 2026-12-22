package org.emsi.Credit_Service.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;

import org.emsi.Credit_Service.dto.TelegramLinkCodeDTO;
import org.emsi.Credit_Service.dto.TelegramLinkStatusDTO;
import org.emsi.Credit_Service.entities.TelegramLink;
import org.emsi.Credit_Service.entities.TelegramLinkCode;
import org.emsi.Credit_Service.exceptions.InvalidLinkCodeException;
import org.emsi.Credit_Service.exceptions.TelegramNotLinkedException;
import org.emsi.Credit_Service.repository.TelegramLinkCodeRepository;
import org.emsi.Credit_Service.repository.TelegramLinkRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TelegramLinkService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 6;

    private final TelegramLinkRepository linkRepository;
    private final TelegramLinkCodeRepository codeRepository;
    private final Duration codeValidity;
    private final SecureRandom random = new SecureRandom();

    public TelegramLinkService(TelegramLinkRepository linkRepository, TelegramLinkCodeRepository codeRepository,
                               @Value("${credit.telegram.link-code-validity:10m}") Duration codeValidity) {
        this.linkRepository = linkRepository;
        this.codeRepository = codeRepository;
        this.codeValidity = codeValidity;
    }

    public TelegramLinkCodeDTO createCode(Long customerId) {
        codeRepository.deleteByCustomerId(customerId);
        codeRepository.flush();
        String code;
        do {
            code = randomCode();
        } while (codeRepository.existsById(code));
        TelegramLinkCode saved = codeRepository.save(TelegramLinkCode.builder()
                .code(code)
                .customerId(customerId)
                .expiresAt(LocalDateTime.now().plus(codeValidity))
                .build());
        return new TelegramLinkCodeDTO(saved.getCode(), saved.getExpiresAt());
    }

    @Transactional(readOnly = true)
    public TelegramLinkStatusDTO status(Long customerId) {
        return linkRepository.findByCustomerId(customerId)
                .map(link -> new TelegramLinkStatusDTO(true, link.getLinkedAt()))
                .orElse(new TelegramLinkStatusDTO(false, null));
    }

    public void unlink(Long customerId) {
        linkRepository.findByCustomerId(customerId).ifPresent(linkRepository::delete);
    }

    public Long link(String chatId, String code) {
        String normalized = code == null ? "" : code.trim().toUpperCase();
        TelegramLinkCode linkCode = codeRepository.findById(normalized)
                .filter(found -> found.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(InvalidLinkCodeException::new);
        codeRepository.delete(linkCode);
        linkRepository.findByChatId(chatId).ifPresent(linkRepository::delete);
        linkRepository.findByCustomerId(linkCode.getCustomerId()).ifPresent(linkRepository::delete);
        linkRepository.flush();
        linkRepository.save(TelegramLink.builder()
                .chatId(chatId)
                .customerId(linkCode.getCustomerId())
                .linkedAt(LocalDateTime.now())
                .build());
        return linkCode.getCustomerId();
    }

    @Transactional(readOnly = true)
    public Long customerIdForChat(String chatId) {
        return linkRepository.findByChatId(chatId)
                .map(TelegramLink::getCustomerId)
                .orElseThrow(TelegramNotLinkedException::new);
    }

    private String randomCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}
