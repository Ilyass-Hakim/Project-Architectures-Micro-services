package org.emsi.Credit_Service.dto;

import java.time.LocalDateTime;

public record TelegramLinkStatusDTO(boolean linked, LocalDateTime linkedAt) {
}
