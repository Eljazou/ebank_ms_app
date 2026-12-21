package com.example.ebank_service.events;

import com.example.ebank_service.entities.Operation;
import com.example.ebank_service.entities.OperationType;

/** Payload published on the {@code bank-operations} topic, keyed by account id. */
public record OperationEvent(String operationId, String accountId, OperationType type, double amount, String occurredAt) {

    public static OperationEvent from(Operation operation) {
        return new OperationEvent(operation.getId(), operation.getAccountId(), operation.getType(),
                operation.getAmount(), operation.getOccurredAt().toString());
    }
}
