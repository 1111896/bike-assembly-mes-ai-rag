package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.InventoryMessageDTO;
import com.bikeassembly.service.MessageConsumeLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 库存变更消息消费者。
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
public class InventoryMessageListener {

    private final MessageConsumeLogService consumeLogService;

    @RabbitListener(queues = MessageQueueConstant.INVENTORY_QUEUE)
    public void handleInventoryMessage(InventoryMessageDTO message) {
        log.info(">>> [库存消息] 收到消息: inventoryId={}, itemId={}, locationId={}, quantity={}, eventType={}, time={}",
                message.getInventoryId(),
                message.getItemId(),
                message.getLocationId(),
                message.getQuantity(),
                message.getEventType(),
                message.getCreateTime());
        consumeLogService.saveConsumeLog("INVENTORY", message.getInventoryId(), null,
                message.getEventType(), message.getCreateTime(), message);
    }
}
