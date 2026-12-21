package com.example.ebank_service.events;

import com.example.ebank_service.entities.OperationType;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OperationEventPublisherTest {

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
    private final OperationEventPublisher publisher =
            new OperationEventPublisher(kafkaTemplate, JsonMapper.builder().build(), "bank-operations");
    private final OperationEvent event =
            new OperationEvent("op-1", "acc-1", OperationType.DEBIT, 42.5, "2026-12-21T10:15:30Z");

    @Test
    void sendsJsonKeyedByAccountId() {
        when(kafkaTemplate.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());

        publisher.publish(event);

        verify(kafkaTemplate).send(eq("bank-operations"), eq("acc-1"), argThat(json ->
                json.contains("\"operationId\":\"op-1\"") && json.contains("\"type\":\"DEBIT\"")
                        && json.contains("\"amount\":42.5") && json.contains("\"occurredAt\":\"2026-12-21T10:15:30Z\"")));
    }

    @Test
    void brokerFailureDoesNotPropagate() {
        when(kafkaTemplate.send(anyString(), anyString(), anyString())).thenThrow(new IllegalStateException("broker down"));

        assertThatCode(() -> publisher.publish(event)).doesNotThrowAnyException();
    }
}
