package com.bikeassembly.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;

/** Cross-node primary-read window after a successful user write. */
@Component
@Slf4j
public class StickyReadCoordinator {
    private static final String KEY_PREFIX = "training:sticky-read:user:";
    private final StringRedisTemplate redis;
    private final Duration ttl;

    public StickyReadCoordinator(StringRedisTemplate redis,
            @Value("${training.database.sticky-read-ms:5000}") long stickyReadMs) {
        this.redis = redis;
        this.ttl = Duration.ofMillis(Math.max(1, stickyReadMs));
    }

    public boolean isSticky(Long userId) {
        if (userId == null) return false;
        try {
            Boolean present = redis.hasKey(key(userId));
            return Boolean.TRUE.equals(present);
        } catch (RuntimeException e) {
            log.warn("Redis 粘滞读查询失败，按主库读处理：{}", e.toString());
            return true;
        }
    }

    public void markWrite(Long userId) {
        if (userId == null) return;
        try {
            redis.opsForValue().set(key(userId), "1", ttl);
        } catch (RuntimeException e) {
            // Routing also fails closed to the primary when Redis is unhealthy.
            log.warn("写入 Redis 粘滞读标记失败，后续读请求将按 Redis 健康状态降级：userId={}, error={}",
                    userId, e.toString());
        }
    }

    public void markAfterSuccessfulResponse(Long userId) {
        if (userId == null) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { markWrite(userId); }
            });
        } else {
            markWrite(userId);
        }
    }

    public static String key(Long userId) { return KEY_PREFIX + userId; }
}
