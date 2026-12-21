package com.example.analytics_service.api;

import com.example.analytics_service.streams.Money;

import java.util.List;

public record Summary(int accounts, long operations, double totalDebit, double totalCredit, double net) {

    public static Summary of(List<AccountIndicators> accounts) {
        double debit = accounts.stream().mapToDouble(AccountIndicators::totalDebit).sum();
        double credit = accounts.stream().mapToDouble(AccountIndicators::totalCredit).sum();
        long operations = accounts.stream().mapToLong(AccountIndicators::count).sum();
        return new Summary(accounts.size(), operations, Money.cents(debit), Money.cents(credit), Money.cents(credit - debit));
    }
}
