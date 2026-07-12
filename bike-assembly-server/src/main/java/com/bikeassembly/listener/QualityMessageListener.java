package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.QualityMessageDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 质检异常消息消费者。
 * <p>
 * 由 {@code app.rabbitmq.enabled} 控制是否加载。
 */
@Component
@Slf4j
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "true")
public class QualityMessageListener {

    @RabbitListener(queues = MessageQueueConstant.QUALITY_QUEUE)
    public void handleQualityMessage(QualityMessageDTO message) {
        log.info(">>> [质检消息] 收到消息: inspectionId={}, workOrderId={}, result={}, eventType={}, time={}",
                message.getInspectionId(),
                message.getWorkOrderId(),
                message.getResult(),
                message.getEventType(),
                message.getCreateTime());
    }
}
