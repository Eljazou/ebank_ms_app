package com.example.ebank_service.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import lombok.*;

import java.time.Instant;

@Entity @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Operation {
    @Id
    private String id;
    private String accountId;
    @Enumerated(EnumType.STRING)
    private OperationType type;
    private double amount;
    private Instant occurredAt;
    private String description;
}
