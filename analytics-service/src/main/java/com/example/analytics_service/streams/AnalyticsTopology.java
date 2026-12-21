package com.example.analytics_service.streams;

import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.state.KeyValueStore;
import org.apache.kafka.streams.state.WindowStore;

import java.time.Duration;

/**
 * bank-operations -> group by account -> count / sum of debits / sum of credits,
 * once for all time and once per tumbling window. Both results are queryable state stores.
 */
public final class AnalyticsTopology {

    public static final String ALL_TIME_STORE = "account-stats-all-time";
    public static final String WINDOWED_STORE = "account-stats-windowed";
    static final Duration GRACE_PERIOD = Duration.ofSeconds(30);

    private AnalyticsTopology() {
    }

    /**
     * @param onProcessed called each time an operation has been aggregated (late ones included)
     * @return the stream of all-time indicator updates
     */
    public static KStream<String, OperationStats> define(StreamsBuilder builder, String topic, Duration windowSize,
                                                         Runnable onProcessed) {
        Serde<OperationEvent> operationSerde = JsonSerdes.of(OperationEvent.class);
        Serde<OperationStats> statsSerde = JsonSerdes.of(OperationStats.class);
        Aggregator<String, OperationEvent, OperationStats> accumulate = (accountId, operation, stats) -> stats.add(operation);

        KGroupedStream<String, OperationEvent> byAccount = builder
                .stream(topic, Consumed.with(Serdes.String(), operationSerde)
                        .withTimestampExtractor(new OccurredAtTimestampExtractor()))
                .filter((accountId, operation) -> accountId != null && operation != null && operation.type() != null)
                .groupByKey(Grouped.with(Serdes.String(), operationSerde));

        byAccount.windowedBy(TimeWindows.ofSizeAndGrace(windowSize, GRACE_PERIOD))
                .aggregate(OperationStats::empty, accumulate,
                        Materialized.<String, OperationStats, WindowStore<Bytes, byte[]>>as(WINDOWED_STORE)
                                .withKeySerde(Serdes.String())
                                .withValueSerde(statsSerde)
                                .withCachingDisabled());

        return byAccount
                .aggregate(OperationStats::empty, accumulate,
                        Materialized.<String, OperationStats, KeyValueStore<Bytes, byte[]>>as(ALL_TIME_STORE)
                                .withKeySerde(Serdes.String())
                                .withValueSerde(statsSerde)
                                .withCachingDisabled())
                .toStream()
                .peek((accountId, stats) -> onProcessed.run());
    }
}
