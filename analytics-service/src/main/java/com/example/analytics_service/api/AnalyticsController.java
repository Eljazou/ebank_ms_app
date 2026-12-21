package com.example.analytics_service.api;

import com.example.analytics_service.streams.AnalyticsQueryService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@RestController
@RequestMapping("/analytics")
public class AnalyticsController {

    private final AnalyticsQueryService queryService;
    private final SnapshotBroadcaster broadcaster;

    public AnalyticsController(AnalyticsQueryService queryService, SnapshotBroadcaster broadcaster) {
        this.queryService = queryService;
        this.broadcaster = broadcaster;
    }

    @GetMapping("/accounts")
    public List<AccountIndicators> accounts() {
        return queryService.accounts();
    }

    /** Per-period indicators; defaults to the last hour. Dates are ISO-8601 instants. */
    @GetMapping("/accounts/{id}/windows")
    public List<WindowIndicators> windows(@PathVariable String id,
                                          @RequestParam(required = false) Instant from,
                                          @RequestParam(required = false) Instant to) {
        Instant end = to != null ? to : Instant.now();
        Instant start = from != null ? from : end.minus(1, ChronoUnit.HOURS);
        if (start.isAfter(end)) throw new IllegalArgumentException("'from' must be before 'to'");
        return queryService.windows(id, start, end);
    }

    @GetMapping("/summary")
    public Summary summary() {
        return queryService.summary();
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return broadcaster.subscribe();
    }
}
