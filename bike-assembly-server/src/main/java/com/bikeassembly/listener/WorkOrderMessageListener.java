package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.WorkOrderMessageDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 工单消息消费者。
 * <p>
 * 由 {@code app.rabbitmq.enabled} 控制是否加载。
 */
@Component
@Slf4j
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "true")
public class WorkOrderMessageListener {

    @RabbitListener(queues = MessageQueueConstant.WORK_ORDER_QUEUE)
    public void handleWorkOrderMessage(WorkOrderMessageDTO message) {
        log.info(">>> [工单消息] 收到消息: workOrderId={}, orderNo={}, eventType={}, planQty={}, time={}",
                message.getWorkOrderId(),
                message.getOrderNo(),
                message.getEventType(),
                message.getPlanQty(),
                message.getCreateTime());
    }
}
