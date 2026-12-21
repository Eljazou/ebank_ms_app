package com.example.analytics_service.streams;

import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.TestInputTopic;
import org.apache.kafka.streams.TopologyTestDriver;
import org.apache.kafka.streams.errors.LogAndContinueExceptionHandler;
import org.apache.kafka.streams.state.KeyValueStore;
import org.apache.kafka.streams.state.WindowStore;
import org.apache.kafka.streams.state.WindowStoreIterator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;

import static org.apache.kafka.streams.KeyValue.pair;
import static org.assertj.core.api.Assertions.assertThat;

class AnalyticsTopologyTest {

    private static final String TOPIC = "bank-operations";
    private static final Instant T0 = Instant.parse("2026-12-21T10:00:00Z");

    private final AtomicInteger processed = new AtomicInteger();
    private TopologyTestDriver driver;
    private TestInputTopic<String, String> input;

    @BeforeEach
    void setUp() {
        StreamsBuilder builder = new StreamsBuilder();
        AnalyticsTopology.define(builder, TOPIC, Duration.ofMinutes(1), processed::incrementAndGet);
        Properties config = new Properties();
        config.put(StreamsConfig.APPLICATION_ID_CONFIG, "analytics-test");
        config.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "dummy:9092");
        // same handler as application.properties
        config.put(StreamsConfig.DESERIALIZATION_EXCEPTION_HANDLER_CLASS_CONFIG, LogAndContinueExceptionHandler.class);
        driver = new TopologyTestDriver(builder.build(), config);
        input = driver.createInputTopic(TOPIC, new StringSerializer(), new StringSerializer());
    }

    @AfterEach
    void tearDown() {
        driver.close();
    }

    private void send(String accountId, String type, double amount, Instant at) {
        input.pipeInput(accountId, """
                {"operationId":"%s","accountId":"%s","type":"%s","amount":%s,"occurredAt":"%s"}"""
                .formatted(at.toEpochMilli(), accountId, type, amount, at));
    }

    @Test
    void computesAllTimeCountAndSumsPerAccount() {
        send("A", "CREDIT", 100, T0);
        send("A", "DEBIT", 30, T0.plusSeconds(10));
        send("A", "DEBIT", 20.5, T0.plusSeconds(90));
        send("B", "CREDIT", 7, T0.plusSeconds(5)); // too late for its window, still counted all-time

        KeyValueStore<String, OperationStats> store = driver.getKeyValueStore(AnalyticsTopology.ALL_TIME_STORE);
        assertThat(store.get("A")).isEqualTo(new OperationStats(3, 50.5, 100));
        assertThat(store.get("A").net()).isEqualTo(49.5);
        assertThat(store.get("B")).isEqualTo(new OperationStats(1, 0, 7));
        assertThat(processed).hasValue(4);
    }

    @Test
    void splitsIndicatorsIntoTumblingWindowsByOccurrenceTime() {
        send("A", "CREDIT", 100, T0.plusSeconds(1));
        send("A", "DEBIT", 30, T0.plusSeconds(59));
        send("A", "DEBIT", 20, T0.plusSeconds(61));

        WindowStore<String, OperationStats> store = driver.getWindowStore(AnalyticsTopology.WINDOWED_STORE);
        List<Object> windows = new ArrayList<>();
        try (WindowStoreIterator<OperationStats> it = store.fetch("A", T0, T0.plusSeconds(120))) {
            it.forEachRemaining(windows::add);
        }
        assertThat(windows).containsExactly(
                pair(T0.toEpochMilli(), new OperationStats(2, 30, 100)),
                pair(T0.plusSeconds(60).toEpochMilli(), new OperationStats(1, 20, 0)));
    }

    @Test
    void skipsMalformedMessages() {
        input.pipeInput("A", "not json");
        send("A", "CREDIT", 10, T0);

        KeyValueStore<String, OperationStats> store = driver.getKeyValueStore(AnalyticsTopology.ALL_TIME_STORE);
        assertThat(store.get("A")).isEqualTo(new OperationStats(1, 0, 10));
    }
}
