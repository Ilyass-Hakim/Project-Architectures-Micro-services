package org.emsi.Analytics_Service.model;

import java.time.Instant;

public record WindowStats(Instant windowStart, Instant windowEnd, AccountStats stats) {
}
