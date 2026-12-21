package com.example.analytics_service.api;

import com.example.analytics_service.streams.OperationStats;

/** All-time indicators of an account, with its most recent window (null if it has expired). */
public record AccountIndicators(String accountId, long count, double totalDebit, double totalCredit, double net,
                                WindowIndicators latestWindow) {

    public static AccountIndicators of(String accountId, OperationStats stats, WindowIndicators latestWindow) {
        return new AccountIndicators(accountId, stats.count(), stats.totalDebit(), stats.totalCredit(), stats.net(),
                latestWindow);
    }
}
