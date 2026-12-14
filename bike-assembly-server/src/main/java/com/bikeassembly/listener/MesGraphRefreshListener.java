package com.bikeassembly.listener;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.MesGraphRefreshEvent;
import com.bikeassembly.service.AiMesGraphRefreshCoordinator;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "true")
public class MesGraphRefreshListener {
    private final AiMesGraphRefreshCoordinator coordinator;

    @RabbitListener(queues = MessageQueueConstant.MES_GRAPH_REFRESH_QUEUE)
    public void onRefresh(MesGraphRefreshEvent event) {
        coordinator.requestRefresh();
    }
}
