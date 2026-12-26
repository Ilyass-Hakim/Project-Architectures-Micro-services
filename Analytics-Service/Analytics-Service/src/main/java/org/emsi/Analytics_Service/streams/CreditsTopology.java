package org.emsi.Analytics_Service.streams;

import java.util.function.Consumer;

import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Materialized;
import org.apache.kafka.streams.state.KeyValueStore;
import org.emsi.Analytics_Service.model.CreditEvent;

import tools.jackson.databind.json.JsonMapper;

public class CreditsTopology {

    public static final String CREDITS_STORE = "credit-requests-store";

    private final String topic;
    private final Serde<CreditEvent> eventSerde;
    private final Consumer<CreditEvent> onUpdate;

    public CreditsTopology(String topic, JsonMapper mapper, Consumer<CreditEvent> onUpdate) {
        this.topic = topic;
        this.eventSerde = JsonSerde.of(CreditEvent.class, mapper);
        this.onUpdate = onUpdate;
    }

    public void build(StreamsBuilder builder) {
        builder.stream(topic, Consumed.with(Serdes.String(), eventSerde))
                .filter((reference, event) -> reference != null && event != null && event.status() != null)
                .toTable(Materialized.<String, CreditEvent, KeyValueStore<Bytes, byte[]>>as(CREDITS_STORE)
                        .withKeySerde(Serdes.String())
                        .withValueSerde(eventSerde))
                .toStream()
                .foreach((reference, event) -> onUpdate.accept(event));
    }
}
