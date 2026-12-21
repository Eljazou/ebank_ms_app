package com.example.analytics_service.api;

import com.example.analytics_service.streams.OperationStats;

import java.time.Instant;

public record WindowIndicators(Instant windowStart, Instant windowEnd, long count,
                               double totalDebit, double totalCredit, double net) {

    public static WindowIndicators of(Instant windowStart, Instant windowEnd, OperationStats stats) {
        return new WindowIndicators(windowStart, windowEnd, stats.count(),
                stats.totalDebit(), stats.totalCredit(), stats.net());
    }
}
