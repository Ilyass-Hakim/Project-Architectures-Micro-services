package org.emsi.Analytics_Service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.TestInputTopic;
import org.apache.kafka.streams.TopologyTestDriver;
import org.apache.kafka.streams.state.KeyValueStore;
import org.apache.kafka.streams.state.WindowStore;
import org.apache.kafka.streams.state.WindowStoreIterator;
import org.emsi.Analytics_Service.model.AccountStats;
import org.emsi.Analytics_Service.streams.OperationsTopology;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

class OperationsTopologyTests {

    private static final Instant T0 = Instant.parse("2026-12-21T10:00:00Z");

    private final List<AccountStats> updates = new ArrayList<>();
    private TopologyTestDriver driver;
    private TestInputTopic<String, String> input;

    @BeforeEach
    void setUp() {
        StreamsBuilder builder = new StreamsBuilder();
        new OperationsTopology("bank-operations", Duration.ofMinutes(1), Duration.ofDays(1),
                JsonMapper.builder().build(), updates::add)
                .build(builder);
        Properties props = new Properties();
        props.put(StreamsConfig.APPLICATION_ID_CONFIG, "analytics-test");
        props.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "dummy:9092");
        driver = new TopologyTestDriver(builder.build(), props);
        input = driver.createInputTopic("bank-operations", new StringSerializer(), new StringSerializer());
    }

    @AfterEach
    void tearDown() {
        driver.close();
    }

    @Test
    void aggregatesTotalsPerAccount() {
        input.pipeInput("acc-1", event(1, "acc-1", "CREDIT", 2000), T0);
        input.pipeInput("acc-1", event(2, "acc-1", "DEBIT", 500), T0.plusSeconds(10));
        input.pipeInput("acc-2", event(3, "acc-2", "DEBIT", 100), T0.plusSeconds(20));

        KeyValueStore<String, AccountStats> totals = driver.getKeyValueStore(OperationsTopology.TOTALS_STORE);
        AccountStats acc1 = totals.get("acc-1");
        assertThat(acc1.operationsCount()).isEqualTo(2);
        assertThat(acc1.creditCount()).isEqualTo(1);
        assertThat(acc1.debitCount()).isEqualTo(1);
        assertThat(acc1.totalCredit()).isEqualTo(2000.0);
        assertThat(acc1.totalDebit()).isEqualTo(500.0);
        assertThat(acc1.customerId()).isEqualTo(2L);
        assertThat(acc1.currency()).isEqualTo("MAD");
        assertThat(totals.get("acc-2").totalDebit()).isEqualTo(100.0);

        assertThat(updates).hasSize(3);
        assertThat(updates.get(1).operationsCount()).isEqualTo(2);
    }

    @Test
    void aggregatesPerTimeWindow() {
        input.pipeInput("acc-1", event(1, "acc-1", "CREDIT", 1000), T0.plusSeconds(5));
        input.pipeInput("acc-1", event(2, "acc-1", "CREDIT", 300), T0.plusSeconds(50));
        input.pipeInput("acc-1", event(3, "acc-1", "DEBIT", 200), T0.plusSeconds(130));

        WindowStore<String, AccountStats> windows = driver.getWindowStore(OperationsTopology.WINDOWS_STORE);
        List<KeyValue<Long, AccountStats>> result = new ArrayList<>();
        try (WindowStoreIterator<AccountStats> it = windows.fetch("acc-1", T0, T0.plusSeconds(300))) {
            it.forEachRemaining(result::add);
        }
        assertThat(result).hasSize(2);
        assertThat(result.get(0).key).isEqualTo(T0.toEpochMilli());
        assertThat(result.get(0).value.operationsCount()).isEqualTo(2);
        assertThat(result.get(0).value.totalCredit()).isEqualTo(1300.0);
        assertThat(result.get(1).key).isEqualTo(T0.plusSeconds(120).toEpochMilli());
        assertThat(result.get(1).value.totalDebit()).isEqualTo(200.0);
    }

    @Test
    void keepsPastWindowsDuringRetention() {
        input.pipeInput("acc-1", event(1, "acc-1", "CREDIT", 1000), T0);
        input.pipeInput("acc-1", event(2, "acc-1", "DEBIT", 400), T0.plus(Duration.ofHours(3)));

        WindowStore<String, AccountStats> windows = driver.getWindowStore(OperationsTopology.WINDOWS_STORE);
        List<KeyValue<Long, AccountStats>> result = new ArrayList<>();
        try (WindowStoreIterator<AccountStats> it = windows.fetch("acc-1", T0, T0.plus(Duration.ofHours(4)))) {
            it.forEachRemaining(result::add);
        }
        assertThat(result).hasSize(2);
        assertThat(result.get(0).value.totalCredit()).isEqualTo(1000.0);
        assertThat(result.get(1).value.totalDebit()).isEqualTo(400.0);
    }

    @Test
    void ignoresMalformedEvents() {
        input.pipeInput("acc-1", "{\"operationId\":9,\"accountId\":\"acc-1\"}", T0);
        input.pipeInput(null, event(1, "acc-1", "CREDIT", 10), T0);

        KeyValueStore<String, AccountStats> totals = driver.getKeyValueStore(OperationsTopology.TOTALS_STORE);
        assertThat(totals.get("acc-1")).isNull();
        assertThat(updates).isEmpty();
    }

    private static String event(long id, String accountId, String type, double amount) {
        return """
                {"operationId":%d,"accountId":"%s","customerId":2,"type":"%s","amount":%s,\
                "currency":"MAD","balanceAfter":0.0,"operationDate":"2026-12-21T10:00:00"}"""
                .formatted(id, accountId, type, amount);
    }
}
