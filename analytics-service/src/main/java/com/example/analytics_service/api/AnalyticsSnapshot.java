package com.example.analytics_service.api;

import java.time.Instant;
import java.util.List;

/** What the SSE stream pushes: the global totals and the per-account indicators. */
public record AnalyticsSnapshot(Summary summary, List<AccountIndicators> accounts, Instant generatedAt) {
}
