package com.example.creditservice.web;

import com.example.creditservice.domain.Channel;
import com.example.creditservice.domain.CreditRequest;
import com.example.creditservice.domain.CreditStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record CreditRequestDto(String reference, BigDecimal amount, int durationMonths,
                               CreditStatus status, String statusLabel, Channel channel,
                               String ownerUsername, String ownerName,
                               Instant createdAt, Instant decidedAt, String decisionReason, String decidedBy) {

    public static CreditRequestDto from(CreditRequest r) {
        return new CreditRequestDto(r.getReference(), r.getAmount(), r.getDurationMonths(),
                r.getStatus(), r.getStatus().label(), r.getChannel(),
                r.getOwner().username(), r.getOwner().fullName(),
                r.getCreatedAt(), r.getDecidedAt(), r.getDecisionReason(), r.getDecidedBy());
    }
}
