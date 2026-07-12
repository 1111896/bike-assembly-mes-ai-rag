package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.InventoryMessageDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 库存变更消息消费者。
 * <p>
 * 由 {@code app.rabbitmq.enabled} 控制是否加载。
 */
@Component
@Slf4j
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "true")
public class InventoryMessageListener {

    @RabbitListener(queues = MessageQueueConstant.INVENTORY_QUEUE)
    public void handleInventoryMessage(InventoryMessageDTO message) {
        log.info(">>> [库存消息] 收到消息: inventoryId={}, itemId={}, locationId={}, quantity={}, eventType={}, time={}",
                message.getInventoryId(),
                message.getItemId(),
                message.getLocationId(),
                message.getQuantity(),
                message.getEventType(),
                message.getCreateTime());
    }
}
