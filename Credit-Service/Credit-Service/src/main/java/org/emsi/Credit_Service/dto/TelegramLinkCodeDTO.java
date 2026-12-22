package org.emsi.Credit_Service.dto;

import java.time.LocalDateTime;

public record TelegramLinkCodeDTO(String code, LocalDateTime expiresAt) {
}
