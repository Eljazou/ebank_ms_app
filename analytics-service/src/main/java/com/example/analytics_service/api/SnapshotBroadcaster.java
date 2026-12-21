package com.example.analytics_service.api;

import com.example.analytics_service.streams.AnalyticsQueryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Pushes a fresh snapshot to every SSE subscriber after operations have been processed.
 * Bursts of operations are coalesced into one push per tick.
 */
@Component
public class SnapshotBroadcaster {

    private static final Logger log = LoggerFactory.getLogger(SnapshotBroadcaster.class);
    static final String EVENT_NAME = "snapshot";

    private final AnalyticsQueryService queryService;
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final AtomicBoolean dirty = new AtomicBoolean();

    public SnapshotBroadcaster(AnalyticsQueryService queryService) {
        this.queryService = queryService;
    }

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(error -> emitters.remove(emitter));
        emitters.add(emitter);
        send(emitter, queryService.snapshot());
        return emitter;
    }

    /** Called by the stream thread each time an operation has been aggregated. */
    public void markDirty() {
        dirty.set(true);
    }

    @Scheduled(fixedDelayString = "${analytics.push-interval:500ms}")
    void pushIfDirty() {
        if (!dirty.getAndSet(false) || emitters.isEmpty()) return;
        try {
            AnalyticsSnapshot snapshot = queryService.snapshot();
            emitters.forEach(emitter -> send(emitter, snapshot));
        } catch (RuntimeException e) {
            log.warn("Analytics snapshot not available yet: {}", e.getMessage());
            dirty.set(true);
        }
    }

    private void send(SseEmitter emitter, AnalyticsSnapshot snapshot) {
        try {
            emitter.send(SseEmitter.event().name(EVENT_NAME).data(snapshot));
        } catch (IOException | IllegalStateException e) {
            emitters.remove(emitter);
            emitter.completeWithError(e);
        }
    }
}
