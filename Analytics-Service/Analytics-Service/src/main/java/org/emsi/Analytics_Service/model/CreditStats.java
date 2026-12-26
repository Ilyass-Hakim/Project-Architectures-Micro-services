package org.emsi.Analytics_Service.model;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public record CreditStats(LocalDate from, LocalDate to, long total, long pending, long accepted, long rejected,
                          Long averageDecisionDelaySeconds, long web, long telegram) {

    public static CreditStats of(Collection<CreditEvent> events, LocalDate from, LocalDate to) {
        List<CreditEvent> inPeriod = events.stream()
                .filter(event -> event.submittedAt() != null)
                .filter(event -> from == null || !submitted(event).isBefore(from.atStartOfDay()))
                .filter(event -> to == null || submitted(event).isBefore(to.plusDays(1).atStartOfDay()))
                .toList();
        double averageDelay = inPeriod.stream()
                .filter(event -> event.decidedAt() != null)
                .mapToLong(event -> Duration.between(submitted(event), LocalDateTime.parse(event.decidedAt())).toSeconds())
                .average().orElse(-1);
        return new CreditStats(from, to, inPeriod.size(),
                count(inPeriod, "PENDING"), count(inPeriod, "ACCEPTED"), count(inPeriod, "REJECTED"),
                averageDelay < 0 ? null : Math.round(averageDelay),
                inPeriod.stream().filter(event -> "WEB".equals(event.channel())).count(),
                inPeriod.stream().filter(event -> "TELEGRAM".equals(event.channel())).count());
    }

    private static LocalDateTime submitted(CreditEvent event) {
        return LocalDateTime.parse(event.submittedAt());
    }

    private static long count(List<CreditEvent> events, String status) {
        return events.stream().filter(event -> status.equals(event.status())).count();
    }
}
