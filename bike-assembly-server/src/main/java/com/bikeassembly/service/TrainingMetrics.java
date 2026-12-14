package com.bikeassembly.service;

import org.springframework.stereotype.Component;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

import java.util.Map;
import java.util.concurrent.atomic.LongAdder;

@Component
public class TrainingMetrics {
    private final LongAdder cacheHits = new LongAdder();
    private final LongAdder cacheMisses = new LongAdder();
    private final LongAdder cacheFailures = new LongAdder();
    private final LongAdder outboxPublished = new LongAdder();
    private final LongAdder outboxRetried = new LongAdder();
    private final LongAdder outboxDead = new LongAdder();
    private final Counter cacheHitCounter;
    private final Counter cacheMissCounter;
    private final Counter cacheFailureCounter;
    private final Counter outboxPublishedCounter;
    private final Counter outboxRetriedCounter;
    private final Counter outboxDeadCounter;
    private final Counter primaryRouteCounter;
    private final Counter replicaRouteCounter;

    public TrainingMetrics(MeterRegistry registry) {
        cacheHitCounter = registry.counter("training.cache.hits");
        cacheMissCounter = registry.counter("training.cache.misses");
        cacheFailureCounter = registry.counter("training.cache.failures");
        outboxPublishedCounter = registry.counter("training.outbox.published");
        outboxRetriedCounter = registry.counter("training.outbox.retried");
        outboxDeadCounter = registry.counter("training.outbox.dead");
        primaryRouteCounter = registry.counter("training.database.route", "target", "primary");
        replicaRouteCounter = registry.counter("training.database.route", "target", "replica");
    }

    public void cacheHit() { cacheHits.increment(); cacheHitCounter.increment(); }
    public void cacheMiss() { cacheMisses.increment(); cacheMissCounter.increment(); }
    public void cacheFailure() { cacheFailures.increment(); cacheFailureCounter.increment(); }
    public void outboxPublished() { outboxPublished.increment(); outboxPublishedCounter.increment(); }
    public void outboxRetried() { outboxRetried.increment(); outboxRetriedCounter.increment(); }
    public void outboxDead() { outboxDead.increment(); outboxDeadCounter.increment(); }
    public void databaseRoute(String target) {
        if ("replica".equals(target)) replicaRouteCounter.increment();
        else primaryRouteCounter.increment();
    }

    public Map<String, Long> snapshot() {
        return Map.of("cacheHits", cacheHits.sum(), "cacheMisses", cacheMisses.sum(),
                "cacheFailures", cacheFailures.sum(), "outboxPublished", outboxPublished.sum(),
                "outboxRetried", outboxRetried.sum(), "outboxDead", outboxDead.sum());
    }
}
