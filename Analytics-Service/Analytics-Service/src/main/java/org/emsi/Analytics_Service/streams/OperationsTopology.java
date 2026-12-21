package org.emsi.Analytics_Service.streams;

import java.time.Duration;
import java.util.function.Consumer;

import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Grouped;
import org.apache.kafka.streams.kstream.KGroupedStream;
import org.apache.kafka.streams.kstream.Materialized;
import org.apache.kafka.streams.kstream.TimeWindows;
import org.apache.kafka.streams.state.KeyValueStore;
import org.apache.kafka.streams.state.WindowStore;
import org.emsi.Analytics_Service.model.AccountStats;
import org.emsi.Analytics_Service.model.OperationEvent;

import tools.jackson.databind.json.JsonMapper;

public class OperationsTopology {

    public static final String TOTALS_STORE = "account-totals-store";
    public static final String WINDOWS_STORE = "account-windows-store";

    private final String topic;
    private final Duration window;
    private final Duration retention;
    private final Serde<OperationEvent> eventSerde;
    private final Serde<AccountStats> statsSerde;
    private final Consumer<AccountStats> onUpdate;

    public OperationsTopology(String topic, Duration window, Duration retention, JsonMapper mapper,
                             Consumer<AccountStats> onUpdate) {
        this.topic = topic;
        this.window = window;
        this.retention = retention;
        this.eventSerde = JsonSerde.of(OperationEvent.class, mapper);
        this.statsSerde = JsonSerde.of(AccountStats.class, mapper);
        this.onUpdate = onUpdate;
    }

    public void build(StreamsBuilder builder) {
        KGroupedStream<String, OperationEvent> byAccount = builder
                .stream(topic, Consumed.with(Serdes.String(), eventSerde))
                .filter((accountId, event) -> accountId != null && event != null && event.type() != null)
                .groupByKey(Grouped.with(Serdes.String(), eventSerde));

        byAccount.aggregate(AccountStats::empty, (accountId, event, stats) -> stats.add(event),
                        Materialized.<String, AccountStats, KeyValueStore<Bytes, byte[]>>as(TOTALS_STORE)
                                .withKeySerde(Serdes.String())
                                .withValueSerde(statsSerde))
                .toStream()
                .foreach((accountId, stats) -> onUpdate.accept(stats));

        byAccount.windowedBy(TimeWindows.ofSizeWithNoGrace(window))
                .aggregate(AccountStats::empty, (accountId, event, stats) -> stats.add(event),
                        Materialized.<String, AccountStats, WindowStore<Bytes, byte[]>>as(WINDOWS_STORE)
                                .withKeySerde(Serdes.String())
                                .withValueSerde(statsSerde)
                                .withRetention(retention));
    }
}
