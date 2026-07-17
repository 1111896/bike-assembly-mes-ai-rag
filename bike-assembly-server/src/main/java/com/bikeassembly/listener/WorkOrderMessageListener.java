package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.WorkOrderMessageDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * [消息消费] 工单消息消费者。
 * [实现情况] 当前消费者仅做日志记录，未实现实际的异步业务处理（如发送通知、触发 ERP 同步等）。
 *   消息链路：ProWorkOrderServiceImpl.saveProWorkOrder → MessageProducerService.sendWorkOrderMessage
 *     → Exchange(bike.mes.exchange) → RoutingKey(bike.mes.work.order) → Queue(bike.mes.work.order.queue)
 *     → WorkOrderMessageListener.handleWorkOrderMessage
 * RabbitMQ 配置由 @ConditionalOnProperty 控制：app.rabbitmq.enabled=true 时才加载。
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
