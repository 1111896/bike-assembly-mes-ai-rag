package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.AndonMessageDTO;
import com.bikeassembly.service.MessageConsumeLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 安灯告警消息消费者。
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
public class AndonMessageListener {

    private final MessageConsumeLogService consumeLogService;

    @RabbitListener(queues = MessageQueueConstant.ANDON_QUEUE)
    public void handleAndonMessage(AndonMessageDTO message) {
        log.info(">>> [安灯消息] 收到消息: alertId={}, alertType={}, level={}, eventType={}, time={}",
                message.getAlertId(),
                message.getAlertType(),
                message.getLevel(),
                message.getEventType(),
                message.getCreateTime());
        consumeLogService.saveConsumeLog("ANDON", message.getAlertId(), null,
                message.getEventType(), message.getCreateTime(), message);
    }
}
