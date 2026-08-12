package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.EquipmentMessageDTO;
import com.bikeassembly.service.MessageConsumeLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 设备维修消息消费者。
 * <p>
 * RabbitMQ 当前定位为"预留通知通道"，收到消息后写入 pro_message_consume_log 留痕
 * （event_id 唯一键做消费幂等），后续如需通知/ERP 同步可扩展业务处理。
 * <p>
 * 由 {@code app.rabbitmq.enabled} 控制是否加载。
 */
@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "true")
public class EquipmentMessageListener {

    private final MessageConsumeLogService consumeLogService;

    @RabbitListener(queues = MessageQueueConstant.EQUIPMENT_QUEUE)
    public void handleEquipmentMessage(EquipmentMessageDTO message) {
        log.info(">>> [设备消息] 收到消息: equipmentId={}, equipmentCode={}, eventType={}, time={}",
                message.getEquipmentId(),
                message.getEquipmentCode(),
                message.getEventType(),
                message.getCreateTime());
        consumeLogService.saveConsumeLog("EQUIPMENT", message.getEquipmentId(), null,
                message.getEventType(), message.getCreateTime(), message);
    }
}
