package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.WorkOrderMessageDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 工单消息消费者。
 */
@Component
@Slf4j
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
