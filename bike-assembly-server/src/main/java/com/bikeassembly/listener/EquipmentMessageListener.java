package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.EquipmentMessageDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 设备维修消息消费者。
 * <p>
 * 由 {@code app.rabbitmq.enabled} 控制是否加载。
 */
@Component
@Slf4j
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "true")
public class EquipmentMessageListener {

    @RabbitListener(queues = MessageQueueConstant.EQUIPMENT_QUEUE)
    public void handleEquipmentMessage(EquipmentMessageDTO message) {
        log.info(">>> [设备消息] 收到消息: equipmentId={}, equipmentCode={}, eventType={}, time={}",
                message.getEquipmentId(),
                message.getEquipmentCode(),
                message.getEventType(),
                message.getCreateTime());
    }
}
