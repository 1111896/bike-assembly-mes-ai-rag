package com.bikeassembly.mq;

import com.bikeassembly.constant.MessageQueueConstant;
import com.bikeassembly.dto.message.WorkOrderMessageDTO;
import com.bikeassembly.entity.SysOutboxEvent;
import com.bikeassembly.mapper.SysOutboxEventMapper;
import com.bikeassembly.service.OutboxPublisher;
import com.bikeassembly.service.TrainingMetrics;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

class OutboxPublisherUnitTest {

    @Test
    void trainingMode_persistsOutbox_withoutDirectPublish() {
        SysOutboxEventMapper mapper = mock(SysOutboxEventMapper.class);
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        OutboxPublisher publisher = publisher(mapper, rabbit);
        ReflectionTestUtils.setField(publisher, "enabled", true);
        ReflectionTestUtils.setField(publisher, "rabbitEnabled", true);

        publisher.publishOrEnqueue(MessageQueueConstant.WORK_ORDER_KEY,
                WorkOrderMessageDTO.builder().workOrderId(1L).eventType("CREATED").build());

        // 工单事件还会产生一个图谱刷新 Outbox 事件，故应写入两条可靠事件。
        verify(mapper, org.mockito.Mockito.times(2)).insert(any(SysOutboxEvent.class));
        verify(rabbit, never()).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    @Test
    void developmentFallback_publishesDirectly_whenOutboxDisabled() {
        SysOutboxEventMapper mapper = mock(SysOutboxEventMapper.class);
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        OutboxPublisher publisher = publisher(mapper, rabbit);
        ReflectionTestUtils.setField(publisher, "enabled", false);
        ReflectionTestUtils.setField(publisher, "rabbitEnabled", true);
        WorkOrderMessageDTO message = WorkOrderMessageDTO.builder()
                .workOrderId(1L).eventType("CREATED").build();

        publisher.publishOrEnqueue(MessageQueueConstant.WORK_ORDER_KEY, message);

        verify(rabbit).convertAndSend(MessageQueueConstant.EXCHANGE,
                MessageQueueConstant.WORK_ORDER_KEY, message);
        verify(mapper, never()).insert(any(SysOutboxEvent.class));
    }

    @Test
    void dispatchFailure_marksEventForRetry() {
        SysOutboxEventMapper mapper = mock(SysOutboxEventMapper.class);
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        OutboxPublisher publisher = publisher(mapper, rabbit);
        ReflectionTestUtils.setField(publisher, "enabled", true);
        ReflectionTestUtils.setField(publisher, "rabbitEnabled", true);

        SysOutboxEvent event = new SysOutboxEvent();
        event.setEventId("evt-retry");
        event.setRoutingKey("unknown.routing.key");
        event.setPayload("{}");
        event.setAttempts(0);
        event.setCreateTime(LocalDateTime.now().minusMinutes(1));
        when(mapper.selectDue(any(LocalDateTime.class), anyInt())).thenReturn(List.of(event));
        when(mapper.claim("evt-retry")).thenReturn(1);

        publisher.dispatch();

        verify(mapper).markFailed(eq("evt-retry"), eq("RETRY"),
                any(LocalDateTime.class), anyString());
    }

    @Test
    void dispatchFailureAfterRetryLimit_marksEventDead() {
        SysOutboxEventMapper mapper = mock(SysOutboxEventMapper.class);
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        OutboxPublisher publisher = publisher(mapper, rabbit);
        ReflectionTestUtils.setField(publisher, "enabled", true);
        ReflectionTestUtils.setField(publisher, "rabbitEnabled", true);

        SysOutboxEvent event = new SysOutboxEvent();
        event.setEventId("evt-dead");
        event.setRoutingKey("unknown.routing.key");
        event.setPayload("{}");
        event.setAttempts(7);
        event.setCreateTime(LocalDateTime.now().minusMinutes(1));
        when(mapper.selectDue(any(LocalDateTime.class), anyInt())).thenReturn(List.of(event));
        when(mapper.claim("evt-dead")).thenReturn(1);

        publisher.dispatch();

        verify(mapper).markFailed(eq("evt-dead"), eq("DEAD"),
                any(LocalDateTime.class), anyString());
    }

    @Test
    void outboxWriteFailure_isReturnedAsBusinessFailure() {
        SysOutboxEventMapper mapper = mock(SysOutboxEventMapper.class);
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        OutboxPublisher publisher = publisher(mapper, rabbit);
        ReflectionTestUtils.setField(publisher, "enabled", true);
        ReflectionTestUtils.setField(publisher, "rabbitEnabled", true);
        when(mapper.insert(any(SysOutboxEvent.class))).thenThrow(new RuntimeException("db down"));

        assertThrows(IllegalStateException.class, () -> publisher.publishOrEnqueue(
                MessageQueueConstant.WORK_ORDER_KEY,
                WorkOrderMessageDTO.builder().workOrderId(1L).eventType("CREATED").build()));
    }

    private static OutboxPublisher publisher(SysOutboxEventMapper mapper, RabbitTemplate rabbit) {
        return new OutboxPublisher(mapper, rabbit, new ObjectMapper(),
                new TrainingMetrics(new SimpleMeterRegistry()));
    }
}
