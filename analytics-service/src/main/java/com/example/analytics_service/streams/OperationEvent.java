package com.example.analytics_service.streams;

import java.time.Instant;

/** Message read from the {@code bank-operations} topic (key = account id). */
public record OperationEvent(String operationId, String accountId, OperationType type, double amount, Instant occurredAt) {
}
