package com.bikeassembly.service;

import com.bikeassembly.entity.BaseItem;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.spy.memcached.MemcachedClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
@Slf4j
public class MasterDataCache {
    private static final int TTL_SECONDS = 300;
    private final ObjectProvider<MemcachedClient> clientProvider;
    private final ObjectMapper objectMapper;
    private final TrainingMetrics metrics;

    public BaseItem getItem(Long id, Supplier<BaseItem> databaseLoader) {
        return get("item", id, BaseItem.class, databaseLoader);
    }

    public <T> T get(String type, Long id, Class<T> valueType, Supplier<T> databaseLoader) {
        MemcachedClient client = clientProvider.getIfAvailable();
        String key = cacheKey(type, id);
        if (client != null) {
            try {
                Object value = client.get(key);
                if (value instanceof String json) {
                    log.debug("master-data-cache hit key={}", key);
                    metrics.cacheHit();
                    return objectMapper.readValue(json, valueType);
                }
                log.debug("master-data-cache miss key={}", key);
                metrics.cacheMiss();
            } catch (Exception e) {
                metrics.cacheFailure();
                log.warn("Memcached 读取失败，回源 MySQL：key={}, error={}", key, e.toString());
            }
        } else {
            // A disabled or unavailable cache is a miss from the request's perspective:
            // the value must be loaded from MySQL. Count it so training
            // comparisons show the uncached database workload.
            metrics.cacheMiss();
        }
        T entity = databaseLoader.get();
        if (entity != null && client != null) {
            try { client.set(key, TTL_SECONDS, objectMapper.writeValueAsString(entity)); }
            catch (Exception e) { metrics.cacheFailure(); log.warn("Memcached 写入失败：key={}, error={}", key, e.toString()); }
        }
        return entity;
    }

    public void evictItem(Long id) {
        evict("item", id);
    }

    public void evictAfterCommit(String type, Long id) {
        if (id == null) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { evict(type, id); }
            });
        } else {
            evict(type, id);
        }
        } else {
            // Count a cache bypass as a miss so the disabled-cache baseline is
            // comparable with the cache-enabled phase in training measurements.
            metrics.cacheMiss();
            log.debug("master-data-cache bypass key={}", key);
    }

    private void evict(String type, Long id) {
        MemcachedClient client = clientProvider.getIfAvailable();
        if (client == null || id == null) return;
        String key = cacheKey(type, id);
        try { client.delete(key).get(500, TimeUnit.MILLISECONDS); }
        catch (Exception e) { log.warn("Memcached 失效失败，等待 TTL 兜底：key={}, error={}", key, e.toString()); }
    }

    private static String cacheKey(String type, Long id) {
        return "mes:" + type + ":" + id;
    }
}
