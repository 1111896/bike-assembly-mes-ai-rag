package com.bikeassembly.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@Component
@RequiredArgsConstructor
@Slf4j
public class AiMesGraphRefreshCoordinator {
    private final AiMesGraphSyncService syncService;
    private final AiKnowledgeGraphService graphService;
    private final AtomicBoolean dirty = new AtomicBoolean(true);
    private final AtomicLong lastRequestedNanos = new AtomicLong();

    public void requestRefresh() {
        dirty.set(true);
        lastRequestedNanos.set(System.nanoTime());
    }

    @Scheduled(fixedDelayString = "${training.neo4j.refresh-interval-ms:3000}",
            initialDelayString = "${training.neo4j.refresh-interval-ms:3000}")
    public void refreshIfDirty() {
        if (!dirty.get() || !graphService.isEnabled()) return;
        long requestedAt = lastRequestedNanos.get();
        long debounceNanos = java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(1500);
        if (requestedAt != 0 && System.nanoTime() - requestedAt < debounceNanos) return;
        if (!dirty.compareAndSet(true, false)) return;
        try {
            var result = syncService.sync();
            log.info("MES 图谱异步刷新完成 eventCoalesced=true nodes={} relations={}",
                    result.graphNodes(), result.graphRelations());
        } catch (Exception e) {
            dirty.set(true);
            log.warn("MES 图谱异步刷新失败，稍后重试: {}", e.toString());
        }
    }
}
