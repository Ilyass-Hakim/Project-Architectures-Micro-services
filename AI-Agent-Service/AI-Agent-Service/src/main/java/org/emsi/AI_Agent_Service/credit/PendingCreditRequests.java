package org.emsi.AI_Agent_Service.credit;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PendingCreditRequests {

    public record Draft(String id, BigDecimal amount, int durationMonths, Instant expiresAt) {
    }

    private final Map<String, Draft> drafts = new ConcurrentHashMap<>();
    private final Duration validity;
    private final Clock clock;

    @Autowired
    public PendingCreditRequests(@Value("${agent.credit.confirmation-validity:10m}") Duration validity) {
        this(validity, Clock.systemUTC());
    }

    PendingCreditRequests(Duration validity, Clock clock) {
        this.validity = validity;
        this.clock = clock;
    }

    public Draft prepare(String chatId, BigDecimal amount, int durationMonths) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Draft draft = new Draft(id, amount, durationMonths, clock.instant().plus(validity));
        drafts.put(chatId, draft);
        return draft;
    }

    public Optional<Draft> current(String chatId) {
        Draft draft = drafts.get(chatId);
        if (draft == null) return Optional.empty();
        if (clock.instant().isAfter(draft.expiresAt())) {
            drafts.remove(chatId, draft);
            return Optional.empty();
        }
        return Optional.of(draft);
    }

    public Optional<Draft> take(String chatId, String id) {
        Optional<Draft> draft = current(chatId).filter(found -> found.id().equals(id));
        draft.ifPresent(found -> drafts.remove(chatId, found));
        return draft;
    }

    public boolean cancel(String chatId, String id) {
        return take(chatId, id).isPresent();
    }
}
