package com.example.statementservice.web;

import com.example.statementservice.domain.Statement;
import com.example.statementservice.domain.StatementLine;

import java.time.Instant;
import java.util.List;

public final class StatementDtos {

    private StatementDtos() {
    }

    public record StatementSummary(Long id, String accountId, String accountType, String period, long customerId,
                                   String customerName, double openingBalance, double closingBalance,
                                   double totalDebits, double totalCredits, int operationCount,
                                   Instant generatedAt) {
        public static StatementSummary of(Statement s) {
            return new StatementSummary(s.getId(), s.getAccountId(), s.getAccountType(), s.getPeriod(),
                    s.getCustomerId(), s.getCustomerName(), s.getOpeningBalance(), s.getClosingBalance(),
                    s.getTotalDebits(), s.getTotalCredits(), s.getOperationCount(), s.getGeneratedAt());
        }
    }

    public record Line(String operationId, Instant occurredAt, String type, double amount, String description) {
        static Line of(StatementLine l) {
            return new Line(l.getOperationId(), l.getOccurredAt(), l.getType().name(), l.getAmount(), l.getDescription());
        }
    }

    public record StatementDetail(StatementSummary summary, List<Line> lines) {
        public static StatementDetail of(Statement s) {
            return new StatementDetail(StatementSummary.of(s), s.getLines().stream().map(Line::of).toList());
        }
    }
}
