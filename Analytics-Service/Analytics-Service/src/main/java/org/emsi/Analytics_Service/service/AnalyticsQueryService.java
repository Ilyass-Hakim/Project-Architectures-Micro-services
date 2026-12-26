package org.emsi.Analytics_Service.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.apache.kafka.streams.KafkaStreams;
import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.StoreQueryParameters;
import org.apache.kafka.streams.kstream.Windowed;
import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.QueryableStoreTypes;
import org.apache.kafka.streams.state.ReadOnlyKeyValueStore;
import org.apache.kafka.streams.state.ReadOnlyWindowStore;
import org.emsi.Analytics_Service.model.AccountStats;
import org.emsi.Analytics_Service.model.CreditEvent;
import org.emsi.Analytics_Service.model.CreditStats;
import org.emsi.Analytics_Service.model.WindowStats;
import org.emsi.Analytics_Service.streams.CreditsTopology;
import org.emsi.Analytics_Service.streams.OperationsTopology;
import org.springframework.kafka.config.StreamsBuilderFactoryBean;
import org.springframework.stereotype.Service;

@Service
public class AnalyticsQueryService {

    private final StreamsBuilderFactoryBean factoryBean;

    public AnalyticsQueryService(StreamsBuilderFactoryBean factoryBean) {
        this.factoryBean = factoryBean;
    }

    public List<AccountStats> totals() {
        List<AccountStats> result = new ArrayList<>();
        try (KeyValueIterator<String, AccountStats> it = totalsStore().all()) {
            it.forEachRemaining(entry -> result.add(entry.value));
        }
        result.sort(Comparator.comparing(AccountStats::operationsCount).reversed());
        return result;
    }

    public AccountStats totals(String accountId) {
        AccountStats stats = totalsStore().get(accountId);
        return stats == null ? AccountStats.empty() : stats;
    }

    public List<WindowStats> windows(Instant from, Instant to) {
        List<WindowStats> result = new ArrayList<>();
        try (KeyValueIterator<Windowed<String>, AccountStats> it = windowsStore().fetchAll(from, to)) {
            it.forEachRemaining(entry -> result.add(toWindowStats(entry)));
        }
        result.sort(Comparator.comparing(WindowStats::windowStart).reversed());
        return result;
    }

    public List<WindowStats> windows(String accountId, Instant from, Instant to) {
        List<WindowStats> result = new ArrayList<>();
        try (KeyValueIterator<Windowed<String>, AccountStats> it = windowsStore().fetch(accountId, accountId, from, to)) {
            it.forEachRemaining(entry -> result.add(toWindowStats(entry)));
        }
        result.sort(Comparator.comparing(WindowStats::windowStart).reversed());
        return result;
    }

    public CreditStats creditStats(LocalDate from, LocalDate to) {
        List<CreditEvent> events = new ArrayList<>();
        ReadOnlyKeyValueStore<String, CreditEvent> store = streams().store(StoreQueryParameters.fromNameAndType(
                CreditsTopology.CREDITS_STORE, QueryableStoreTypes.keyValueStore()));
        try (KeyValueIterator<String, CreditEvent> it = store.all()) {
            it.forEachRemaining(entry -> events.add(entry.value));
        }
        return CreditStats.of(events, from, to);
    }

    private static WindowStats toWindowStats(KeyValue<Windowed<String>, AccountStats> entry) {
        return new WindowStats(entry.key.window().startTime(), entry.key.window().endTime(), entry.value);
    }

    private ReadOnlyKeyValueStore<String, AccountStats> totalsStore() {
        return streams().store(StoreQueryParameters.fromNameAndType(
                OperationsTopology.TOTALS_STORE, QueryableStoreTypes.keyValueStore()));
    }

    private ReadOnlyWindowStore<String, AccountStats> windowsStore() {
        return streams().store(StoreQueryParameters.fromNameAndType(
                OperationsTopology.WINDOWS_STORE, QueryableStoreTypes.windowStore()));
    }

    private KafkaStreams streams() {
        KafkaStreams streams = factoryBean.getKafkaStreams();
        if (streams == null || streams.state() != KafkaStreams.State.RUNNING)
            throw new AnalyticsUnavailableException();
        return streams;
    }
}
