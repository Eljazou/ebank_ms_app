package com.example.statementservice.batch;

import java.time.Instant;
import java.util.List;

/** Ce que l'ebank-service renvoie pour un compte et un mois (GET /operations/monthly?month=AAAA-MM). */
public record MonthlyAccountOperations(
        String accountId,
        String accountType,
        long customerId,
        String customerName,
        String customerEmail,
        String month,
        double balanceAtPeriodEnd,
        List<Operation> operations) {

    public record Operation(String id, String accountId, String type, double amount, Instant occurredAt,
                            String description) {
    }
}
