package com.bikeassembly.service.impl;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.AndonMessageDTO;
import com.bikeassembly.dto.message.EquipmentMessageDTO;
import com.bikeassembly.dto.message.InventoryMessageDTO;
import com.bikeassembly.dto.message.QualityMessageDTO;
import com.bikeassembly.dto.message.WorkOrderMessageDTO;
import com.bikeassembly.service.MessageProducerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 消息生产者服务实现。
 * <p>
 * 由 {@code app.rabbitmq.enabled} 控制是否加载。
 */
@Service
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "true")
public class MessageProducerServiceImpl implements MessageProducerService {

    private final RabbitTemplate rabbitTemplate;

    @Override
    public void sendWorkOrderMessage(WorkOrderMessageDTO message) {
        log.info("发送工单消息 -> exchange={}, key={}, payload={}",
                MessageQueueConstant.EXCHANGE, MessageQueueConstant.WORK_ORDER_KEY, message);
        rabbitTemplate.convertAndSend(
                MessageQueueConstant.EXCHANGE,
                MessageQueueConstant.WORK_ORDER_KEY,
                message
        );
    }

    @Override
    public void sendInventoryMessage(InventoryMessageDTO message) {
        log.info("发送库存消息 -> exchange={}, key={}, payload={}",
                MessageQueueConstant.EXCHANGE, MessageQueueConstant.INVENTORY_KEY, message);
        rabbitTemplate.convertAndSend(
                MessageQueueConstant.EXCHANGE,
                MessageQueueConstant.INVENTORY_KEY,
                message
        );
    }

    @Override
    public void sendQualityMessage(QualityMessageDTO message) {
        log.info("发送质检消息 -> exchange={}, key={}, payload={}",
                MessageQueueConstant.EXCHANGE, MessageQueueConstant.QUALITY_KEY, message);
        rabbitTemplate.convertAndSend(
                MessageQueueConstant.EXCHANGE,
                MessageQueueConstant.QUALITY_KEY,
                message
        );
    }

    @Override
    public void sendEquipmentMessage(EquipmentMessageDTO message) {
        log.info("发送设备消息 -> exchange={}, key={}, payload={}",
                MessageQueueConstant.EXCHANGE, MessageQueueConstant.EQUIPMENT_KEY, message);
        rabbitTemplate.convertAndSend(
                MessageQueueConstant.EXCHANGE,
                MessageQueueConstant.EQUIPMENT_KEY,
                message
        );
    }

    @Override
    public void sendAndonMessage(AndonMessageDTO message) {
        log.info("发送安灯消息 -> exchange={}, key={}, payload={}",
                MessageQueueConstant.EXCHANGE, MessageQueueConstant.ANDON_KEY, message);
        rabbitTemplate.convertAndSend(
                MessageQueueConstant.EXCHANGE,
                MessageQueueConstant.ANDON_KEY,
                message
        );
    }
}
