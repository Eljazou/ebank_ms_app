package com.example.ebank_service.dto;

import com.example.ebank_service.entities.OperationType;

public record OperationRequest(OperationType type, double amount, String description) {
}
