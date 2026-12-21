package com.example.ebankbot.credit;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/** Demande de crédit telle que renvoyée par les outils MCP du credit-service. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CreditRequestView(String reference, String status, BigDecimal amount, Integer durationMonths,
                                String createdAt, String decisionReason, String decidedAt) {
}
