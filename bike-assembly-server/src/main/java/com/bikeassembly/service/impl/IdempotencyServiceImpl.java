package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bikeassembly.entity.ProIdempotencyRecord;
import com.bikeassembly.mapper.ProIdempotencyRecordMapper;
import com.bikeassembly.service.IdempotencyService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * [答辩重点] 请求幂等服务实现 —— 基于独立幂等记录表 pro_idempotency_record。
 * [消息幂等] 防止重复提交的核心机制：
 *   1. tryAcquire：原子占位幂等键（INSERT IF NOT EXISTS）
 *   2. 同 key 同 hash → 重复请求（返回 -1）
 *   3. 同 key 不同 hash → 幂等键冲突（返回 -2）
 *   4. 上次失败（processStatus=2）→ 允许重试
 * [并发控制] insertIfAbsent 使用 INSERT ... WHERE NOT EXISTS 语法防止并发占位
 * [实现情况] 当前为独立幂等服务，未与 RabbitMQ 消费端集成（消息消费没有调用此服务做幂等判断）
 */
@Service
@Slf4j
public class IdempotencyServiceImpl implements IdempotencyService {

    /** 幂等记录默认过期时间（24 小时） */
    private static final int DEFAULT_EXPIRE_HOURS = 24;

    @Autowired
    private ProIdempotencyRecordMapper idempotencyRecordMapper;

    @Override
    public long tryAcquire(String idempotencyKey, String businessType,
                           String action, String requestHash, Long operatorId) {
        // 1. 先查询是否已存在
        ProIdempotencyRecord existing = getExisting(idempotencyKey, businessType, action);
        if (existing != null) {
            if (existing.getRequestHash().equals(requestHash)) {
                // 同 key 同内容
                if ("2".equals(existing.getProcessStatus())) {
                    // 上次失败 → 返回记录 ID 允许重试
                    log.info("幂等记录上次失败，允许重试：key={}, id={}", idempotencyKey, existing.getId());
                    return existing.getId();
                }
                // 处理中(0) 或 已成功(1) → 视为重复请求
                log.info("幂等重复请求：key={}, businessType={}, action={}", idempotencyKey, businessType, action);
                return -1;
            }
            // 同 key 不同内容 = 幂等键冲突
            log.warn("幂等键冲突：key={}, businessType={}, action={}", idempotencyKey, businessType, action);
            return -2;
        }

        // 2. 原子占位
        ProIdempotencyRecord record = new ProIdempotencyRecord();
        record.setIdempotencyKey(idempotencyKey);
        record.setBusinessType(businessType);
        record.setAction(action);
        record.setRequestHash(requestHash);
        record.setProcessStatus("0"); // 处理中
        record.setOperatorId(operatorId);
        record.setCreateTime(LocalDateTime.now());
        record.setExpireTime(LocalDateTime.now().plusHours(DEFAULT_EXPIRE_HOURS));

        int rows = idempotencyRecordMapper.insertIfAbsent(record);
        if (rows == 0) {
            // 并发冲突：另一个线程抢先占位
            ProIdempotencyRecord concurrent = getExisting(idempotencyKey, businessType, action);
            if (concurrent != null && concurrent.getRequestHash().equals(requestHash)) {
                log.info("并发占位冲突，但请求内容相同：key={}", idempotencyKey);
                return -1;
            }
            log.warn("并发占位冲突，请求内容不同：key={}", idempotencyKey);
            return -2;
        }

        // 3. 查询插入后的实际 ID
        ProIdempotencyRecord inserted = getExisting(idempotencyKey, businessType, action);
        log.info("幂等占位成功：key={}, id={}", idempotencyKey, inserted != null ? inserted.getId() : 0);
        return inserted != null ? inserted.getId() : rows;
    }

    @Override
    public void markSuccess(long recordId, Long businessId, String responseData) {
        if (recordId <= 0) return;
        idempotencyRecordMapper.updateResult(recordId, "1", 0, responseData, businessId);
    }

    @Override
    public void markFailure(long recordId, int responseCode, String responseData) {
        if (recordId <= 0) return;
        idempotencyRecordMapper.updateResult(recordId, "2", responseCode, responseData, null);
    }

    @Override
    public String getExistingResponse(String idempotencyKey, String businessType, String action) {
        ProIdempotencyRecord record = getExisting(idempotencyKey, businessType, action);
        if (record != null && "1".equals(record.getProcessStatus())) {
            return record.getResponseData();
        }
        return null;
    }

    private ProIdempotencyRecord getExisting(String idempotencyKey, String businessType, String action) {
        return idempotencyRecordMapper.selectOne(
                new LambdaQueryWrapper<ProIdempotencyRecord>()
                        .eq(ProIdempotencyRecord::getIdempotencyKey, idempotencyKey)
                        .eq(ProIdempotencyRecord::getBusinessType, businessType)
                        .eq(ProIdempotencyRecord::getAction, action)
                        .last("LIMIT 1"));
    }
}
