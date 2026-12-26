package org.emsi.Analytics_Service.web;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.emsi.Analytics_Service.model.AccountStats;
import org.emsi.Analytics_Service.model.CreditStats;
import org.emsi.Analytics_Service.model.WindowStats;
import org.emsi.Analytics_Service.service.AnalyticsQueryService;
import org.emsi.Analytics_Service.service.StatsNotifier;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsRestController {

    private final AnalyticsQueryService queryService;
    private final StatsNotifier notifier;

    public AnalyticsRestController(AnalyticsQueryService queryService, StatsNotifier notifier) {
        this.queryService = queryService;
        this.notifier = notifier;
    }

    @GetMapping("/accounts")
    public List<AccountStats> totals() {
        return queryService.totals();
    }

    @GetMapping("/accounts/{accountId}")
    public AccountStats totals(@PathVariable String accountId) {
        return queryService.totals(accountId);
    }

    @GetMapping("/windows")
    public List<WindowStats> windows(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return queryService.windows(start(from), end(to));
    }

    @GetMapping("/accounts/{accountId}/windows")
    public List<WindowStats> windows(@PathVariable String accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return queryService.windows(accountId, start(from), end(to));
    }

    @GetMapping("/credits/stats")
    public CreditStats creditStats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return queryService.creditStats(from, to);
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return notifier.subscribe();
    }

    private static Instant start(Instant from) {
        return from == null ? Instant.now().minus(Duration.ofHours(24)) : from;
    }

    private static Instant end(Instant to) {
        return to == null ? Instant.now() : to;
    }
}
