package com.bikeassembly.service;

/**
 * V3.4 请求幂等服务。
 * 基于独立幂等记录表 pro_idempotency_record 实现。
 */
public interface IdempotencyService {

    /**
     * 尝试原子占位幂等键。
     *
     * @return 幂等记录 ID（占位成功），或 -1（key 已存在，hash 相同 = 重复请求），
     *         或 -2（key 已存在，hash 不同 = 幂等键冲突）
     */
    long tryAcquire(String idempotencyKey, String businessType,
                    String action, String requestHash, Long operatorId);

    /**
     * 标记幂等记录为成功并保存业务结果。
     */
    void markSuccess(long recordId, Long businessId, String responseData);

    /**
     * 标记幂等记录为失败。
     */
    void markFailure(long recordId, int responseCode, String responseData);

    /**
     * 获取已存在的成功幂等记录的响应数据。
     */
    String getExistingResponse(String idempotencyKey, String businessType, String action);
}
