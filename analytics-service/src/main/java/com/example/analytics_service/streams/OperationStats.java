package com.example.analytics_service.streams;

/** Running indicators of one account, stored in the Kafka Streams state stores. */
public record OperationStats(long count, double totalDebit, double totalCredit) {

    public static OperationStats empty() {
        return new OperationStats(0, 0, 0);
    }

    public OperationStats add(OperationEvent operation) {
        return switch (operation.type()) {
            case DEBIT -> new OperationStats(count + 1, Money.cents(totalDebit + operation.amount()), totalCredit);
            case CREDIT -> new OperationStats(count + 1, totalDebit, Money.cents(totalCredit + operation.amount()));
        };
    }

    public double net() {
        return Money.cents(totalCredit - totalDebit);
    }
}
