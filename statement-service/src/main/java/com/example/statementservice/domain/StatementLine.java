package com.example.statementservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.Instant;

/** Une opération du mois, telle qu'elle figure sur le relevé. */
@Embeddable
public class StatementLine {

    @Column(name = "operation_id", nullable = false)
    private String operationId;
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private OperationType type;
    @Column(name = "amount", nullable = false)
    private double amount;
    @Column(name = "description")
    private String description;

    protected StatementLine() {
    }

    public StatementLine(String operationId, Instant occurredAt, OperationType type, double amount, String description) {
        this.operationId = operationId;
        this.occurredAt = occurredAt;
        this.type = type;
        this.amount = amount;
        this.description = description;
    }

    public String getOperationId() { return operationId; }
    public Instant getOccurredAt() { return occurredAt; }
    public OperationType getType() { return type; }
    public double getAmount() { return amount; }
    public String getDescription() { return description; }
}
