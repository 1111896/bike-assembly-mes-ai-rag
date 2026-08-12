package com.bikeassembly.service;

import java.time.LocalDateTime;

/**
 * 消息消费留痕服务。
 * <p>
 * RabbitMQ 当前定位为"预留通知通道"，消费者统一把收到的事件写入 pro_message_consume_log
 * （event_id 唯一键做消费幂等），后续如需接入真实通知/ERP 同步，可在此扩展业务处理。
 */
public interface MessageConsumeLogService {

    /**
     * 保存一条消息消费记录。
     *
     * @param aggregateType 聚合类型（WORK_ORDER / INSPECTION / INVENTORY / EQUIPMENT / ANDON）
     * @param aggregateId   聚合ID（业务实体主键）
     * @param workOrderId   关联工单ID（无则传 null）
     * @param eventType     事件类型
     * @param eventTime     事件时间（无则取当前时间）
     * @param messageBody   消息体（序列化为 JSON 快照）
     */
    void saveConsumeLog(String aggregateType, Long aggregateId, Long workOrderId,
                        String eventType, LocalDateTime eventTime, Object messageBody);
}
