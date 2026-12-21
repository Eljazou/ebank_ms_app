package com.example.analytics_service.streams;

import com.example.analytics_service.api.SnapshotBroadcaster;
import com.example.analytics_service.config.AnalyticsProperties;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.KStream;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
@EnableKafkaStreams
public class KafkaStreamsConfig {

    /** Created on startup if missing, so the stream does not fail before the first operation is published. */
    @Bean
    NewTopic operationsTopic(AnalyticsProperties properties) {
        return TopicBuilder.name(properties.operationsTopic()).partitions(1).replicas(1).build();
    }

    @Bean
    KStream<String, OperationStats> analyticsTopology(StreamsBuilder builder, AnalyticsProperties properties,
                                                      SnapshotBroadcaster broadcaster) {
        return AnalyticsTopology.define(builder, properties.operationsTopic(), properties.windowSize(),
                broadcaster::markDirty);
    }
}
