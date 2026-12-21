package com.example.analytics_service.streams;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.streams.processor.TimestampExtractor;

/** Windows are based on when the operation happened, not on when Kafka received it. */
public class OccurredAtTimestampExtractor implements TimestampExtractor {

    @Override
    public long extract(ConsumerRecord<Object, Object> record, long partitionTime) {
        if (record.value() instanceof OperationEvent event && event.occurredAt() != null) {
            return event.occurredAt().toEpochMilli();
        }
        return record.timestamp();
    }
}
