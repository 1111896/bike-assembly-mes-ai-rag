package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.entity.ProIdempotencyRecord;
import com.bikeassembly.exception.IdempotentKeyConflictException;
import com.bikeassembly.mapper.ProIdempotencyRecordMapper;
import com.bikeassembly.service.IdempotencyService;
import com.bikeassembly.service.IdempotentResult;
import com.bikeassembly.utils.IdempotencyUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * [答辩重点] 请求幂等服务实现 —— 基于独立幂等记录表 pro_idempotency_record。
 *
 * [幂等保护] 核心机制：
 *   1. 校验 Idempotency-Key 合法性（非空、长度、控制字符）
 *   2. 计算请求参数 SHA-256 摘要
 *   3. 原子占位（INSERT IGNORE + 唯一索引），成功者获得业务执行权
 *   4. 唯一键冲突时分三种情况：
 *      a. 相同摘要 → 重复请求，返回首次结果
 *      b. 不同摘要 → 幂等键冲突，返回 409
 *      c. PROCESSING 超时 → 允许接管执行
 *   5. 业务成功 → 标记 SUCCESS + 保存响应
 *   6. 业务失败 → 标记 FAILED，允许同 Key 重试
 *
 * [并发控制] 依赖数据库唯一索引 uk_idm_user_op_key (operator_id, business_type, action, idempotency_key)
 *   保证同一用户、同一业务、同一操作使用同一幂等键时只插入一条记录。
 *   使用 INSERT IGNORE 而非先查后插，避免 TOCTOU 竞态条件。
 *
 * [事务说明] 幂等记录使用独立事务（REQUIRES_NEW），与业务事务分离：
 *   - 优点：业务回滚时幂等记录不受影响（FAILED 状态允许重试）
 *   - PROCESSING 超时恢复机制处理异常退出场景
 */
@Service
@Slf4j
public class IdempotencyServiceImpl implements IdempotencyService {

    /** 幂等记录默认过期时间（24 小时） */
    private static final int DEFAULT_EXPIRE_HOURS = 24;

    /** PROCESSING 状态超时时间（分钟），超时后可被新请求接管 */
    private static final int PROCESSING_TIMEOUT_MINUTES = 5;

    @Autowired
    private ProIdempotencyRecordMapper idempotencyRecordMapper;

    /**
     * [兼容旧接口] 使用已计算好的请求摘要字符串进行幂等检查。
     * 已有测试代码使用此方法，新业务代码应使用基于请求对象的 tryAcquire。
     */
    @Override
    @Deprecated
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public IdempotentResult tryAcquire(String idempotencyKey, String businessType,
                                        String action, String requestHash, Long operatorId) {
        // 构建一个包装对象以便复用同一逻辑
        java.util.Map<String, Object> wrapper = new java.util.LinkedHashMap<>();
        wrapper.put("_hash", requestHash);

        // 用自定义 hash 直接执行核心逻辑
        String validatedKey = IdempotencyUtils.validateIdempotencyKey(idempotencyKey);

        // 原子占位
        ProIdempotencyRecord record = new ProIdempotencyRecord();
        record.setIdempotencyKey(validatedKey);
        record.setBusinessType(businessType);
        record.setAction(action);
        record.setRequestHash(requestHash);
        record.setProcessStatus(ProIdempotencyRecord.STATUS_PROCESSING);
        record.setOperatorId(operatorId);
        record.setCreateTime(LocalDateTime.now());
        record.setUpdatedAt(LocalDateTime.now());
        record.setExpireTime(LocalDateTime.now().plusHours(DEFAULT_EXPIRE_HOURS));

        int rows;
        try {
            rows = idempotencyRecordMapper.insertIfAbsent(record);
        } catch (DuplicateKeyException e) {
            rows = 0;
        }

        if (rows > 0) {
            ProIdempotencyRecord inserted = getExisting(validatedKey, businessType, action, operatorId);
            long recordId = inserted != null ? inserted.getId() : -1;
            return IdempotentResult.acquired(recordId);
        }

        // 查询已有记录
        ProIdempotencyRecord existing = getExisting(validatedKey, businessType, action, operatorId);
        if (existing == null) {
            // 重试一次
            try {
                rows = idempotencyRecordMapper.insertIfAbsent(record);
            } catch (DuplicateKeyException e) {
                rows = 0;
            }
            if (rows > 0) {
                existing = getExisting(validatedKey, businessType, action, operatorId);
                long recordId = existing != null ? existing.getId() : -1;
                return IdempotentResult.acquired(recordId);
            }
            existing = getExisting(validatedKey, businessType, action, operatorId);
            if (existing == null) {
                throw new RuntimeException("幂等记录异常");
            }
        }

        if (!requestHash.equals(existing.getRequestHash())) {
            throw new IdempotentKeyConflictException(MessageConstant.IDEMPOTENCY_KEY_CONFLICT);
        }

        String status = existing.getProcessStatus();
        if (ProIdempotencyRecord.STATUS_SUCCESS.equals(status)) {
            return IdempotentResult.duplicate(existing.getId(), existing.getResponseData());
        }
        if (ProIdempotencyRecord.STATUS_PROCESSING.equals(status)) {
            if (isProcessingTimedOut(existing)) {
                idempotencyRecordMapper.updateStatusOnly(existing.getId(), ProIdempotencyRecord.STATUS_PROCESSING);
                return IdempotentResult.acquired(existing.getId());
            }
            return IdempotentResult.processing(existing.getId(), MessageConstant.IDEMPOTENCY_PROCESSING);
        }
        if (ProIdempotencyRecord.STATUS_FAILED.equals(status)) {
            idempotencyRecordMapper.updateStatusOnly(existing.getId(), ProIdempotencyRecord.STATUS_PROCESSING);
            return IdempotentResult.acquired(existing.getId());
        }

        return IdempotentResult.duplicate(existing.getId(), existing.getResponseData());
    }

    // ==================== 核心幂等执行入口 ====================

    /**
     * 执行幂等保护下的业务操作。
     *
     * [调用方式] Service 层在业务方法开头调用此方法：
     * <pre>
     *   IdempotentResult result = idempotencyService.executeIdempotently(
     *       businessType, action, idempotencyKey, requestObj);
     *   if (result.isDuplicate()) {
     *       return result.getExistingResponse();
     *   }
     *   // ... 执行业务逻辑 ...
     *   idempotencyService.markSuccess(result.getRecordId(), businessId, responseJson);
     * </pre>
     *
     * @param businessType 业务类型（WORK_ORDER / WORK_PROCESS / INSPECTION）
     * @param action       操作动作（unified_report / start / release / ...）
     * @param idempotencyKey 客户端传入的幂等键
     * @param requestObj   请求参数对象（用于计算 SHA-256 摘要）
     * @param operatorId   当前用户 ID
     * @return 幂等结果：包含 recordId、是否重复、已有响应等信息
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public IdempotentResult tryAcquire(String idempotencyKey, String businessType,
                                        String action, Object requestObj, Long operatorId) {
        // 1. 校验幂等键合法性
        String validatedKey = IdempotencyUtils.validateIdempotencyKey(idempotencyKey);

        // 2. 计算请求摘要
        String requestHash = IdempotencyUtils.computeHash(requestObj);

        // 3. 先尝试原子占位（INSERT IGNORE）
        ProIdempotencyRecord record = buildRecord(validatedKey, businessType, action,
                requestHash, operatorId);

        int rows;
        try {
            rows = idempotencyRecordMapper.insertIfAbsent(record);
        } catch (DuplicateKeyException e) {
            // 极端并发场景：INSERT IGNORE 被 DuplicateKeyException 打断
            rows = 0;
        }

        if (rows > 0) {
            // 占位成功 → 获得业务执行权
            ProIdempotencyRecord inserted = getExisting(validatedKey, businessType, action, operatorId);
            long recordId = inserted != null ? inserted.getId() : -1;
            log.info("幂等占位成功：userId={}, businessType={}, action={}, key={}, recordId={}",
                    operatorId, businessType, action, truncateKey(validatedKey), recordId);
            return IdempotentResult.acquired(recordId);
        }

        // 4. 占位失败 → 查询已有记录
        ProIdempotencyRecord existing = getExisting(validatedKey, businessType, action, operatorId);
        if (existing == null) {
            // 极端情况：INSERT IGNORE 返回 0 但查不到记录，重试一次
            log.warn("幂等占位冲突但查询不到已有记录，重试：key={}", truncateKey(validatedKey));
            try {
                rows = idempotencyRecordMapper.insertIfAbsent(record);
            } catch (DuplicateKeyException e) {
                rows = 0;
            }
            if (rows > 0) {
                existing = getExisting(validatedKey, businessType, action, operatorId);
                long recordId = existing != null ? existing.getId() : -1;
                return IdempotentResult.acquired(recordId);
            }
            existing = getExisting(validatedKey, businessType, action, operatorId);
            if (existing == null) {
                log.error("幂等占位完全失败，无法获取已有记录：key={}", truncateKey(validatedKey));
                throw new RuntimeException("幂等记录异常，请联系管理员");
            }
        }

        // 5. 检查请求摘要是否一致
        if (!requestHash.equals(existing.getRequestHash())) {
            // 同 Key 不同参数 → 冲突
            log.warn("幂等键冲突：userId={}, businessType={}, action={}, key={}",
                    operatorId, businessType, action, truncateKey(validatedKey));
            throw new IdempotentKeyConflictException(MessageConstant.IDEMPOTENCY_KEY_CONFLICT);
        }

        // 6. 根据已有记录状态判断
        String status = existing.getProcessStatus();

        if (ProIdempotencyRecord.STATUS_SUCCESS.equals(status)) {
            // 已成功 → 返回重复请求
            log.info("幂等重复请求（已成功）：key={}, recordId={}", truncateKey(validatedKey), existing.getId());
            return IdempotentResult.duplicate(existing.getId(), existing.getResponseData());
        }

        if (ProIdempotencyRecord.STATUS_PROCESSING.equals(status)) {
            // PROCESSING → 检查是否超时
            if (isProcessingTimedOut(existing)) {
                // 超时：接管执行权（仅重置状态和时间戳，保留原有 responseCode/businessId）
                log.warn("PROCESSING 超时，接管执行：key={}, recordId={}, createTime={}",
                        truncateKey(validatedKey), existing.getId(), existing.getCreateTime());
                idempotencyRecordMapper.updateStatusOnly(existing.getId(),
                        ProIdempotencyRecord.STATUS_PROCESSING);
                return IdempotentResult.acquired(existing.getId());
            }
            // 未超时：返回处理中
            log.info("幂等请求处理中：key={}, recordId={}", truncateKey(validatedKey), existing.getId());
            return IdempotentResult.processing(existing.getId(),
                    existing.getResponseData() != null ? existing.getResponseData() : MessageConstant.IDEMPOTENCY_PROCESSING);
        }

        if (ProIdempotencyRecord.STATUS_FAILED.equals(status)) {
            // 上次失败 → 允许重试（仅重置状态和时间戳）
            log.info("幂等记录上次失败，允许重试：key={}, recordId={}", truncateKey(validatedKey), existing.getId());
            idempotencyRecordMapper.updateStatusOnly(existing.getId(),
                    ProIdempotencyRecord.STATUS_PROCESSING);
            return IdempotentResult.acquired(existing.getId());
        }

        // 未知状态，按重复处理
        log.warn("幂等记录未知状态：key={}, status={}", truncateKey(validatedKey), status);
        return IdempotentResult.duplicate(existing.getId(), existing.getResponseData());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void markSuccess(long recordId, Long businessId, String responseData) {
        if (recordId <= 0) {
            log.warn("markSuccess 跳过：recordId={}", recordId);
            return;
        }
        idempotencyRecordMapper.updateResult(recordId,
                ProIdempotencyRecord.STATUS_SUCCESS, 0, responseData, businessId);
        log.info("幂等记录标记成功：recordId={}, businessId={}", recordId, businessId);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void markFailure(long recordId, int responseCode, String responseData) {
        if (recordId <= 0) {
            log.warn("markFailure 跳过：recordId={}", recordId);
            return;
        }
        idempotencyRecordMapper.updateResult(recordId,
                ProIdempotencyRecord.STATUS_FAILED, responseCode, responseData, null);
        log.info("幂等记录标记失败：recordId={}, responseCode={}", recordId, responseCode);
    }

    @Override
    public String getExistingResponse(String idempotencyKey, String businessType,
                                       String action, Long operatorId) {
        ProIdempotencyRecord record = getExisting(idempotencyKey, businessType, action, operatorId);
        if (record != null && ProIdempotencyRecord.STATUS_SUCCESS.equals(record.getProcessStatus())) {
            return record.getResponseData();
        }
        return null;
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 构建幂等记录对象。
     */
    private ProIdempotencyRecord buildRecord(String key, String businessType, String action,
                                              String requestHash, Long operatorId) {
        ProIdempotencyRecord record = new ProIdempotencyRecord();
        record.setIdempotencyKey(key);
        record.setBusinessType(businessType);
        record.setAction(action);
        record.setRequestHash(requestHash);
        record.setProcessStatus(ProIdempotencyRecord.STATUS_PROCESSING);
        record.setOperatorId(operatorId);
        record.setCreateTime(LocalDateTime.now());
        record.setUpdatedAt(LocalDateTime.now());
        record.setExpireTime(LocalDateTime.now().plusHours(DEFAULT_EXPIRE_HOURS));
        return record;
    }

    /**
     * 查询已有幂等记录（按唯一索引精确匹配）。
     */
    private ProIdempotencyRecord getExisting(String idempotencyKey, String businessType,
                                              String action, Long operatorId) {
        return idempotencyRecordMapper.selectOne(
                new LambdaQueryWrapper<ProIdempotencyRecord>()
                        .eq(ProIdempotencyRecord::getOperatorId, operatorId)
                        .eq(ProIdempotencyRecord::getBusinessType, businessType)
                        .eq(ProIdempotencyRecord::getAction, action)
                        .eq(ProIdempotencyRecord::getIdempotencyKey, idempotencyKey)
                        .last("LIMIT 1"));
    }

    /**
     * 判断 PROCESSING 状态的记录是否已超时。
     */
    private boolean isProcessingTimedOut(ProIdempotencyRecord record) {
        if (record.getCreateTime() == null) {
            return true;
        }
        return record.getCreateTime().plusMinutes(PROCESSING_TIMEOUT_MINUTES)
                .isBefore(LocalDateTime.now());
    }

    /**
     * 截断幂等键用于日志输出（避免日志中输出完整 Key）。
     */
    private String truncateKey(String key) {
        if (key == null) return "null";
        if (key.length() <= 8) return key;
        return key.substring(0, 8) + "...";
    }
}
