package com.example.analytics_service.streams;

import com.example.analytics_service.api.AccountIndicators;
import com.example.analytics_service.api.AnalyticsSnapshot;
import com.example.analytics_service.api.Summary;
import com.example.analytics_service.api.WindowIndicators;
import com.example.analytics_service.config.AnalyticsProperties;
import org.apache.kafka.streams.KafkaStreams;
import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.StoreQueryParameters;
import org.apache.kafka.streams.errors.InvalidStateStoreException;
import org.apache.kafka.streams.state.*;
import org.springframework.kafka.config.StreamsBuilderFactoryBean;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Interactive queries on the local state stores of the analytics topology. */
@Service
public class AnalyticsQueryService {

    private final StreamsBuilderFactoryBean streamsFactory;
    private final Duration windowSize;

    public AnalyticsQueryService(StreamsBuilderFactoryBean streamsFactory, AnalyticsProperties properties) {
        this.streamsFactory = streamsFactory;
        this.windowSize = properties.windowSize();
    }

    public List<AccountIndicators> accounts() {
        ReadOnlyWindowStore<String, OperationStats> windows = windowedStore();
        List<AccountIndicators> result = new ArrayList<>();
        try (KeyValueIterator<String, OperationStats> all = allTimeStore().all()) {
            all.forEachRemaining(entry -> result.add(AccountIndicators.of(entry.key, entry.value, latestWindow(windows, entry.key))));
        }
        result.sort(Comparator.comparingLong(AccountIndicators::count).reversed().thenComparing(AccountIndicators::accountId));
        return result;
    }

    public List<WindowIndicators> windows(String accountId, Instant from, Instant to) {
        List<WindowIndicators> result = new ArrayList<>();
        try (WindowStoreIterator<OperationStats> iterator = windowedStore().fetch(accountId, from, to)) {
            iterator.forEachRemaining(entry -> result.add(window(entry)));
        }
        return result;
    }

    public Summary summary() {
        return Summary.of(accounts());
    }

    public AnalyticsSnapshot snapshot() {
        List<AccountIndicators> accounts = accounts();
        return new AnalyticsSnapshot(Summary.of(accounts), accounts, Instant.now());
    }

    private WindowIndicators latestWindow(ReadOnlyWindowStore<String, OperationStats> store, String accountId) {
        try (WindowStoreIterator<OperationStats> newestFirst = store.backwardFetch(accountId, Instant.EPOCH, Instant.now())) {
            return newestFirst.hasNext() ? window(newestFirst.next()) : null;
        }
    }

    private WindowIndicators window(KeyValue<Long, OperationStats> entry) {
        Instant start = Instant.ofEpochMilli(entry.key);
        return WindowIndicators.of(start, start.plus(windowSize), entry.value);
    }

    private ReadOnlyKeyValueStore<String, OperationStats> allTimeStore() {
        return streams().store(StoreQueryParameters.fromNameAndType(
                AnalyticsTopology.ALL_TIME_STORE, QueryableStoreTypes.keyValueStore()));
    }

    private ReadOnlyWindowStore<String, OperationStats> windowedStore() {
        return streams().store(StoreQueryParameters.fromNameAndType(
                AnalyticsTopology.WINDOWED_STORE, QueryableStoreTypes.windowStore()));
    }

    private KafkaStreams streams() {
        KafkaStreams streams = streamsFactory.getKafkaStreams();
        if (streams == null) throw new InvalidStateStoreException("Kafka Streams is not started yet");
        return streams;
    }
}
