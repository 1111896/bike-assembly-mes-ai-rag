package com.bikeassembly.service;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.entity.SysOutboxEvent;
import com.bikeassembly.mapper.SysOutboxEventMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {
    private static final Map<String, Class<?>> PAYLOAD_TYPES = Map.of(
            MessageQueueConstant.WORK_ORDER_KEY, com.bikeassembly.dto.message.WorkOrderMessageDTO.class,
            MessageQueueConstant.INVENTORY_KEY, com.bikeassembly.dto.message.InventoryMessageDTO.class,
            MessageQueueConstant.QUALITY_KEY, com.bikeassembly.dto.message.QualityMessageDTO.class,
            MessageQueueConstant.EQUIPMENT_KEY, com.bikeassembly.dto.message.EquipmentMessageDTO.class,
            MessageQueueConstant.ANDON_KEY, com.bikeassembly.dto.message.AndonMessageDTO.class,
            MessageQueueConstant.ERP_KEY, com.bikeassembly.dto.message.ErpSyncMessageDTO.class,
            MessageQueueConstant.MES_GRAPH_REFRESH_KEY, com.bikeassembly.dto.message.MesGraphRefreshEvent.class);

    private final SysOutboxEventMapper mapper;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final TrainingMetrics metrics;
    @Value("${training.outbox.enabled:false}")
    private boolean enabled;
    @Value("${app.rabbitmq.enabled:false}")
    private boolean rabbitEnabled;

    public void requestGraphRefresh(String triggerType) {
        if (!rabbitEnabled) return;
        publishOrEnqueue(MessageQueueConstant.MES_GRAPH_REFRESH_KEY,
                new com.bikeassembly.dto.message.MesGraphRefreshEvent(triggerType));
    }

    public void publishOrEnqueue(String routingKey, Object payload) {
        if (!enabled) {
            rabbitTemplate.convertAndSend(MessageQueueConstant.EXCHANGE, routingKey, payload);
            if (isGraphRelevant(routingKey)) {
                rabbitTemplate.convertAndSend(MessageQueueConstant.EXCHANGE,
                        MessageQueueConstant.MES_GRAPH_REFRESH_KEY,
                        new com.bikeassembly.dto.message.MesGraphRefreshEvent(payload.getClass().getSimpleName()));
            }
            return;
        }
        try {
            enqueue(routingKey, payload);
            if (isGraphRelevant(routingKey)) {
                enqueue(MessageQueueConstant.MES_GRAPH_REFRESH_KEY,
                        new com.bikeassembly.dto.message.MesGraphRefreshEvent(payload.getClass().getSimpleName()));
            }
        } catch (Exception e) {
            if (enabled && TransactionSynchronizationManager.isActualTransactionActive()) {
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            }
            throw new IllegalStateException("写入 Outbox 失败", e);
        }
    }

    private void enqueue(String routingKey, Object payload) throws Exception {
        SysOutboxEvent event = new SysOutboxEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setRoutingKey(routingKey);
        event.setEventType(payload.getClass().getSimpleName());
        event.setPayload(objectMapper.writeValueAsString(payload));
        event.setStatus("PENDING");
        event.setAttempts(0);
        event.setCreateTime(LocalDateTime.now());
        event.setNextRetryAt(event.getCreateTime());
        mapper.insert(event);
    }

    private static boolean isGraphRelevant(String routingKey) {
        return MessageQueueConstant.WORK_ORDER_KEY.equals(routingKey)
                || MessageQueueConstant.QUALITY_KEY.equals(routingKey)
                || MessageQueueConstant.EQUIPMENT_KEY.equals(routingKey);
    }

    @Scheduled(fixedDelayString = "${training.outbox.poll-ms:500}", initialDelayString = "${training.outbox.initial-delay-ms:1500}")
    public void dispatch() {
        if (!enabled) return;
        LocalDateTime now = LocalDateTime.now();
        mapper.recoverStale(now, now.minusMinutes(5));
        for (SysOutboxEvent event : mapper.selectDue(now, 100)) {
            if (mapper.claim(event.getEventId()) == 0) continue;
            try {
                Class<?> payloadType = PAYLOAD_TYPES.get(event.getRoutingKey());
                if (payloadType == null) throw new IllegalArgumentException("未知消息路由");
                Object body = objectMapper.readValue(event.getPayload(), payloadType);
                MessagePostProcessor withEventId = message -> {
                    message.getMessageProperties().setCorrelationId(event.getEventId());
                    message.getMessageProperties().setHeader("eventId", event.getEventId());
                    return message;
                };
                CorrelationData confirmation = new CorrelationData(event.getEventId());
                rabbitTemplate.convertAndSend(MessageQueueConstant.EXCHANGE, event.getRoutingKey(), body,
                        withEventId, confirmation);
                var confirm = confirmation.getFuture().get(5, java.util.concurrent.TimeUnit.SECONDS);
                if (!confirm.isAck()) throw new IllegalStateException("RabbitMQ 未确认发布：" + confirm.getReason());
                if (confirmation.getReturned() != null) throw new IllegalStateException("RabbitMQ 未路由 Outbox 消息");
                mapper.markPublished(event.getEventId(), LocalDateTime.now());
                metrics.outboxPublished();
            } catch (Exception e) {
                int attempts = event.getAttempts() == null ? 1 : event.getAttempts() + 1;
                String state = attempts >= 8 ? "DEAD" : "RETRY";
                long seconds = Math.min(300, 1L << Math.min(attempts, 8));
                mapper.markFailed(event.getEventId(), state, now.plusSeconds(seconds), e.getMessage());
                if ("DEAD".equals(state)) metrics.outboxDead(); else metrics.outboxRetried();
                log.error("Outbox 发布失败 eventId={}, status={}, attempts={}", event.getEventId(), state, attempts, e);
            }
        }
    }
}
