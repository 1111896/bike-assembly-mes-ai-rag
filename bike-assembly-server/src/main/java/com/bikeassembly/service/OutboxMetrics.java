package com.bikeassembly.service;

import com.bikeassembly.mapper.SysOutboxEventMapper;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

@Component
@Slf4j
public class OutboxMetrics {
    private final SysOutboxEventMapper mapper;
    private final AtomicLong pending = new AtomicLong(-1);
    private final AtomicLong retry = new AtomicLong(-1);
    private final AtomicLong dead = new AtomicLong(-1);

    public OutboxMetrics(SysOutboxEventMapper mapper, MeterRegistry registry) {
        this.mapper = mapper;
        registry.gauge("training.outbox.pending", pending);
        registry.gauge("training.outbox.retry", retry);
        registry.gauge("training.outbox.dead", dead);
    }

    @Scheduled(fixedDelayString = "${training.outbox.metrics-interval-ms:10000}",
            initialDelayString = "${training.outbox.metrics-interval-ms:10000}")
    public void refresh() {
        try {
            pending.set(0);
            retry.set(0);
            dead.set(0);
            for (var row : mapper.selectStatusCounts()) {
                String status = String.valueOf(row.get("status"));
                long total = ((Number) row.get("total")).longValue();
                switch (status) {
                    case "PENDING", "PUBLISHING" -> pending.addAndGet(total);
                    case "RETRY" -> { pending.addAndGet(total); retry.set(total); }
                    case "DEAD" -> dead.set(total);
                    default -> { }
                }
            }
        } catch (Exception e) {
            pending.set(-1);
            retry.set(-1);
            dead.set(-1);
            log.debug("读取 Outbox 队列指标失败: {}", e.toString());
        }
    }
}
