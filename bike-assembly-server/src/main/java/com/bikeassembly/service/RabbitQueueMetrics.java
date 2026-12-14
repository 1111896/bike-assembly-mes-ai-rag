package com.bikeassembly.service;

import com.bikeassembly.constant.MessageQueueConstant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicLong;

@Component
@Slf4j
public class RabbitQueueMetrics {
    private static final List<String> QUEUES = List.of(
            MessageQueueConstant.WORK_ORDER_QUEUE, MessageQueueConstant.INVENTORY_QUEUE,
            MessageQueueConstant.QUALITY_QUEUE, MessageQueueConstant.EQUIPMENT_QUEUE,
            MessageQueueConstant.ANDON_QUEUE, MessageQueueConstant.ERP_QUEUE,
            MessageQueueConstant.WORK_ORDER_DEAD_QUEUE, MessageQueueConstant.INVENTORY_DEAD_QUEUE,
            MessageQueueConstant.QUALITY_DEAD_QUEUE, MessageQueueConstant.EQUIPMENT_DEAD_QUEUE,
            MessageQueueConstant.ANDON_DEAD_QUEUE, MessageQueueConstant.ERP_DEAD_QUEUE,
            MessageQueueConstant.MES_GRAPH_REFRESH_QUEUE, MessageQueueConstant.MES_GRAPH_REFRESH_DEAD_QUEUE);

    private final ObjectProvider<RabbitAdmin> rabbitAdminProvider;
    private final java.util.Map<String, AtomicLong> queueDepths = new LinkedHashMap<>();

    public RabbitQueueMetrics(ObjectProvider<RabbitAdmin> rabbitAdminProvider, MeterRegistry registry) {
        this.rabbitAdminProvider = rabbitAdminProvider;
        for (String queue : QUEUES) {
            AtomicLong depth = new AtomicLong(-1);
            queueDepths.put(queue, depth);
            registry.gauge("training.rabbitmq.queue.messages", Tags.of("queue", queue), depth, AtomicLong::get);
        }
    }

    @Scheduled(fixedDelayString = "${training.rabbitmq.metrics-interval-ms:15000}",
            initialDelayString = "${training.rabbitmq.metrics-interval-ms:15000}")
    public void refresh() {
        RabbitAdmin rabbitAdmin = rabbitAdminProvider.getIfAvailable();
        if (rabbitAdmin == null) return;
        queueDepths.forEach((queue, depth) -> {
            try {
                Properties properties = rabbitAdmin.getQueueProperties(queue);
                Object messageCount = properties == null ? null : properties.get("QUEUE_MESSAGE_COUNT");
                depth.set(messageCount instanceof Number number ? number.longValue() : -1);
            } catch (Exception e) {
                depth.set(-1);
                log.debug("读取 RabbitMQ 队列深度失败，queue={}: {}", queue, e.toString());
            }
        });
    }
}
