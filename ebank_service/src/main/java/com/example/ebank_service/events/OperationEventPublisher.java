package com.example.ebank_service.events;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sends recorded operations to Kafka once their transaction is committed.
 * Kafka is optional: a broker failure is logged and never rolls back or fails the operation.
 */
@Component
@Slf4j
public class OperationEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;
    private final String topic;

    public OperationEventPublisher(KafkaTemplate<String, String> kafkaTemplate, JsonMapper jsonMapper,
                                   @Value("${ebank.kafka.operations-topic:bank-operations}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
        this.topic = topic;
    }

    @TransactionalEventListener
    public void publish(OperationEvent event) {
        try {
            kafkaTemplate.send(topic, event.accountId(), jsonMapper.writeValueAsString(event))
                    .whenComplete((result, error) -> {
                        if (error != null) logFailure(event, error);
                    });
        } catch (RuntimeException e) {
            logFailure(event, e);
        }
    }

    private void logFailure(OperationEvent event, Throwable error) {
        log.warn("Operation {} not published to Kafka topic {}: {}", event.operationId(), topic, error.getMessage());
    }
}
