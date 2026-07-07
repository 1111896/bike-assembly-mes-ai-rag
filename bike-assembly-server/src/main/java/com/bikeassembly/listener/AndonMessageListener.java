package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.AndonMessageDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 安灯告警消息消费者。
 */
@Component
@Slf4j
public class AndonMessageListener {

    @RabbitListener(queues = MessageQueueConstant.ANDON_QUEUE)
    public void handleAndonMessage(AndonMessageDTO message) {
        log.info(">>> [安灯消息] 收到消息: alertId={}, alertType={}, level={}, eventType={}, time={}",
                message.getAlertId(),
                message.getAlertType(),
                message.getLevel(),
                message.getEventType(),
                message.getCreateTime());
    }
}
