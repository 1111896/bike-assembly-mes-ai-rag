package com.bikeassembly.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.util.Map;

@Component
@ConditionalOnProperty(prefix = "training.websocket-cluster", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class WsClusterBroadcaster {
    public static final String CHANNEL = "bike:mes:ws:events";
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final String nodeId = System.getenv().getOrDefault("NODE_ID", "local");

    public void publish(String clientType, Long userId, WsMessageDTO message) {
        try {
            redis.convertAndSend(CHANNEL, objectMapper.writeValueAsString(
                    new Envelope(nodeId, clientType, userId, message)));
        } catch (Exception e) {
            log.warn("Redis WebSocket 广播失败，保留当前节点推送：{}", e.toString());
        }
    }

    public Envelope decode(byte[] body) throws Exception {
        return objectMapper.readValue(body, Envelope.class);
    }

    public record Envelope(String nodeId, String clientType, Long userId, WsMessageDTO message) { }
}
