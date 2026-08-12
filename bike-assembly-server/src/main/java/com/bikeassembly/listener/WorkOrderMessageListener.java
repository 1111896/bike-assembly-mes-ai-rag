package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.WorkOrderMessageDTO;
import com.bikeassembly.service.MessageConsumeLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * [消息消费] 工单消息消费者。
 * [实现情况] RabbitMQ 当前定位为"预留通知通道"，收到消息后写入 pro_message_consume_log 留痕
 *   （event_id 唯一键做消费幂等），后续如需通知/ERP 同步可在 MessageConsumeLogService 扩展。
 *   消息链路：ProWorkOrderServiceImpl.saveProWorkOrder → MessageProducerService.sendWorkOrderMessage
 *     → Exchange(bike.mes.exchange) → RoutingKey(bike.mes.work.order) → Queue(bike.mes.work.order.queue)
 *     → WorkOrderMessageListener.handleWorkOrderMessage
 * RabbitMQ 配置由 @ConditionalOnProperty 控制：app.rabbitmq.enabled=true 时才加载。
 */
@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "true")
public class WorkOrderMessageListener {

    private final MessageConsumeLogService consumeLogService;

    @RabbitListener(queues = MessageQueueConstant.WORK_ORDER_QUEUE)
    public void handleWorkOrderMessage(WorkOrderMessageDTO message) {
        log.info(">>> [工单消息] 收到消息: workOrderId={}, orderNo={}, eventType={}, planQty={}, time={}",
                message.getWorkOrderId(),
                message.getOrderNo(),
                message.getEventType(),
                message.getPlanQty(),
                message.getCreateTime());
        consumeLogService.saveConsumeLog("WORK_ORDER", message.getWorkOrderId(), message.getWorkOrderId(),
                message.getEventType(), message.getCreateTime(), message);
    }
}
