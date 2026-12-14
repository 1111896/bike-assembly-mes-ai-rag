package com.bikeassembly.config;

import com.bikeassembly.constant.MessageQueueConstant;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 配置：声明交换机、队列、绑定关系，配置 JSON 消息转换器。
 * <p>
 * 由 {@code app.rabbitmq.enabled} 控制是否加载。
 * 设为 {@code false} 时，整个 MQ 基础设施不会被创建。
 */
@Configuration
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "true")
public class RabbitMQConfiguration {

    // ==================== 交换机 ====================

    @Bean
    public DirectExchange bikeMesExchange() {
        return new DirectExchange(MessageQueueConstant.EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(MessageQueueConstant.DEAD_LETTER_EXCHANGE, true, false);
    }

    // ==================== 队列 ====================

    /** 工单通知队列 */
    @Bean
    public Queue workOrderQueue() {
        return mainQueue(MessageQueueConstant.WORK_ORDER_QUEUE, MessageQueueConstant.WORK_ORDER_DEAD_QUEUE);
    }

    /** 库存变更队列 */
    @Bean
    public Queue inventoryQueue() {
        return mainQueue(MessageQueueConstant.INVENTORY_QUEUE, MessageQueueConstant.INVENTORY_DEAD_QUEUE);
    }

    /** 质检异常队列 */
    @Bean
    public Queue qualityQueue() {
        return mainQueue(MessageQueueConstant.QUALITY_QUEUE, MessageQueueConstant.QUALITY_DEAD_QUEUE);
    }

    /** 设备维修队列 */
    @Bean
    public Queue equipmentQueue() {
        return mainQueue(MessageQueueConstant.EQUIPMENT_QUEUE, MessageQueueConstant.EQUIPMENT_DEAD_QUEUE);
    }

    /** 安灯告警队列 */
    @Bean
    public Queue andonQueue() {
        return mainQueue(MessageQueueConstant.ANDON_QUEUE, MessageQueueConstant.ANDON_DEAD_QUEUE);
    }

    /** ERP 同步队列 */
    @Bean
    public Queue erpQueue() {
        return mainQueue(MessageQueueConstant.ERP_QUEUE, MessageQueueConstant.ERP_DEAD_QUEUE);
    }

    private Queue mainQueue(String name, String deadQueue) {
        return QueueBuilder.durable(name)
                .withArgument("x-dead-letter-exchange", MessageQueueConstant.DEAD_LETTER_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", deadQueue)
                .build();
    }

    @Bean public Queue workOrderDeadQueue() { return QueueBuilder.durable(MessageQueueConstant.WORK_ORDER_DEAD_QUEUE).build(); }
    @Bean public Queue inventoryDeadQueue() { return QueueBuilder.durable(MessageQueueConstant.INVENTORY_DEAD_QUEUE).build(); }
    @Bean public Queue qualityDeadQueue() { return QueueBuilder.durable(MessageQueueConstant.QUALITY_DEAD_QUEUE).build(); }
    @Bean public Queue equipmentDeadQueue() { return QueueBuilder.durable(MessageQueueConstant.EQUIPMENT_DEAD_QUEUE).build(); }
    @Bean public Queue andonDeadQueue() { return QueueBuilder.durable(MessageQueueConstant.ANDON_DEAD_QUEUE).build(); }
    @Bean public Queue erpDeadQueue() { return QueueBuilder.durable(MessageQueueConstant.ERP_DEAD_QUEUE).build(); }
    @Bean public Queue mesGraphRefreshQueue() {
        return QueueBuilder.durable(MessageQueueConstant.MES_GRAPH_REFRESH_QUEUE)
                .withArgument("x-dead-letter-exchange", MessageQueueConstant.DEAD_LETTER_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", MessageQueueConstant.MES_GRAPH_REFRESH_DEAD_QUEUE).build();
    }
    @Bean public Queue mesGraphRefreshDeadQueue() {
        return QueueBuilder.durable(MessageQueueConstant.MES_GRAPH_REFRESH_DEAD_QUEUE).build();
    }

    @Bean public Binding workOrderDeadBinding() { return deadBinding(workOrderDeadQueue(), MessageQueueConstant.WORK_ORDER_DEAD_QUEUE); }
    @Bean public Binding inventoryDeadBinding() { return deadBinding(inventoryDeadQueue(), MessageQueueConstant.INVENTORY_DEAD_QUEUE); }
    @Bean public Binding qualityDeadBinding() { return deadBinding(qualityDeadQueue(), MessageQueueConstant.QUALITY_DEAD_QUEUE); }
    @Bean public Binding equipmentDeadBinding() { return deadBinding(equipmentDeadQueue(), MessageQueueConstant.EQUIPMENT_DEAD_QUEUE); }
    @Bean public Binding andonDeadBinding() { return deadBinding(andonDeadQueue(), MessageQueueConstant.ANDON_DEAD_QUEUE); }
    @Bean public Binding erpDeadBinding() { return deadBinding(erpDeadQueue(), MessageQueueConstant.ERP_DEAD_QUEUE); }
    @Bean public Binding mesGraphRefreshDeadBinding() {
        return deadBinding(mesGraphRefreshDeadQueue(), MessageQueueConstant.MES_GRAPH_REFRESH_DEAD_QUEUE);
    }

    private Binding deadBinding(Queue queue, String route) {
        return BindingBuilder.bind(queue).to(deadLetterExchange()).with(route);
    }

    // ==================== 绑定关系 ====================

    @Bean
    public Binding workOrderBinding() {
        return BindingBuilder.bind(workOrderQueue())
                .to(bikeMesExchange())
                .with(MessageQueueConstant.WORK_ORDER_KEY);
    }

    @Bean
    public Binding inventoryBinding() {
        return BindingBuilder.bind(inventoryQueue())
                .to(bikeMesExchange())
                .with(MessageQueueConstant.INVENTORY_KEY);
    }

    @Bean
    public Binding qualityBinding() {
        return BindingBuilder.bind(qualityQueue())
                .to(bikeMesExchange())
                .with(MessageQueueConstant.QUALITY_KEY);
    }

    @Bean
    public Binding equipmentBinding() {
        return BindingBuilder.bind(equipmentQueue())
                .to(bikeMesExchange())
                .with(MessageQueueConstant.EQUIPMENT_KEY);
    }

    @Bean
    public Binding andonBinding() {
        return BindingBuilder.bind(andonQueue())
                .to(bikeMesExchange())
                .with(MessageQueueConstant.ANDON_KEY);
    }

    @Bean
    public Binding erpBinding() {
        return BindingBuilder.bind(erpQueue())
                .to(bikeMesExchange())
                .with(MessageQueueConstant.ERP_KEY);
    }

    @Bean
    public Binding mesGraphRefreshBinding() {
        return BindingBuilder.bind(mesGraphRefreshQueue()).to(bikeMesExchange())
                .with(MessageQueueConstant.MES_GRAPH_REFRESH_KEY);
    }

    // ==================== 消息转换器 ====================

    /**
     * 使用 Jackson JSON 序列化/反序列化消息体。
     */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
