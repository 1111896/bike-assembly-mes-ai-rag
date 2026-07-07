package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.EquipmentMessageDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 设备维修消息消费者。
 */
@Component
@Slf4j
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
