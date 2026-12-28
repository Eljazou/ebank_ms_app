package com.example.ebank_service.dto;

import com.example.ebank_service.entities.Operation;

import java.util.List;

/**
 * Raw data for the monthly statement of one account: its operations of the month and its balance at the end
 * of the month. The statement-service (Spring Batch) computes the totals and the opening balance.
 */
public record MonthlyAccountOperations(
        String accountId,
        String accountType,
        long customerId,
        String customerName,
        String customerEmail,
        String month,
        double balanceAtPeriodEnd,
        List<Operation> operations) {
}
