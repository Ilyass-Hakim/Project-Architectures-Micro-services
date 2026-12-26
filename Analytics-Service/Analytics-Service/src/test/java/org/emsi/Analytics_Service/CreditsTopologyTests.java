package org.emsi.Analytics_Service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.TestInputTopic;
import org.apache.kafka.streams.TopologyTestDriver;
import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.KeyValueStore;
import org.emsi.Analytics_Service.model.CreditEvent;
import org.emsi.Analytics_Service.model.CreditStats;
import org.emsi.Analytics_Service.streams.CreditsTopology;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

class CreditsTopologyTests {

    private final List<CreditEvent> updates = new ArrayList<>();
    private TopologyTestDriver driver;
    private TestInputTopic<String, String> input;

    @BeforeEach
    void setUp() {
        StreamsBuilder builder = new StreamsBuilder();
        new CreditsTopology("credit-events", JsonMapper.builder().build(), updates::add).build(builder);
        Properties props = new Properties();
        props.put(StreamsConfig.APPLICATION_ID_CONFIG, "analytics-credits-test");
        props.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "dummy:9092");
        driver = new TopologyTestDriver(builder.build(), props);
        input = driver.createInputTopic("credit-events", new StringSerializer(), new StringSerializer());
    }

    @AfterEach
    void tearDown() {
        driver.close();
    }

    @Test
    void keepsTheLatestStateOfEachCreditRequest() {
        input.pipeInput("CR-1", event("CR-1", "WEB", "PENDING", "2026-12-20T10:00:00", null));
        input.pipeInput("CR-2", event("CR-2", "TELEGRAM", "PENDING", "2026-12-20T11:00:00", null));
        input.pipeInput("CR-1", event("CR-1", "WEB", "ACCEPTED", "2026-12-20T10:00:00", "2026-12-20T12:00:00"));

        KeyValueStore<String, CreditEvent> store = driver.getKeyValueStore(CreditsTopology.CREDITS_STORE);
        assertThat(store.get("CR-1").status()).isEqualTo("ACCEPTED");
        assertThat(store.get("CR-2").status()).isEqualTo("PENDING");
        assertThat(updates).hasSize(3);
    }

    @Test
    void computesDashboardStatsForBothChannelsAndPeriod() {
        input.pipeInput("CR-1", event("CR-1", "WEB", "ACCEPTED", "2026-12-20T10:00:00", "2026-12-20T12:00:00"));
        input.pipeInput("CR-2", event("CR-2", "TELEGRAM", "REJECTED", "2026-12-20T11:00:00", "2026-12-20T15:00:00"));
        input.pipeInput("CR-3", event("CR-3", "TELEGRAM", "PENDING", "2026-12-21T09:00:00", null));
        input.pipeInput("CR-4", event("CR-4", "WEB", "PENDING", "2026-12-15T09:00:00", null));

        List<CreditEvent> events = new ArrayList<>();
        KeyValueStore<String, CreditEvent> store = driver.getKeyValueStore(CreditsTopology.CREDITS_STORE);
        try (KeyValueIterator<String, CreditEvent> it = store.all()) {
            it.forEachRemaining(entry -> events.add(entry.value));
        }

        CreditStats all = CreditStats.of(events, null, null);
        assertThat(all.total()).isEqualTo(4);
        assertThat(all.web()).isEqualTo(2);
        assertThat(all.telegram()).isEqualTo(2);

        CreditStats period = CreditStats.of(events, LocalDate.parse("2026-12-20"), LocalDate.parse("2026-12-21"));
        assertThat(period.total()).isEqualTo(3);
        assertThat(period.pending()).isEqualTo(1);
        assertThat(period.accepted()).isEqualTo(1);
        assertThat(period.rejected()).isEqualTo(1);
        assertThat(period.averageDecisionDelaySeconds()).isEqualTo(3 * 3600);
    }

    private static String event(String reference, String channel, String status, String submittedAt, String decidedAt) {
        return """
                {"reference":"%s","customerId":2,"channel":"%s","status":"%s","amount":50000,"durationMonths":24,\
                "submittedAt":"%s","decidedAt":%s}""".formatted(reference, channel, status, submittedAt,
                decidedAt == null ? "null" : "\"" + decidedAt + "\"");
    }
}
