package com.bikeassembly.ws;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Component
@ConditionalOnProperty(prefix = "training.websocket-cluster", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class WsClusterSubscriber implements MessageListener {
    private final WsClusterBroadcaster broadcaster;
    private final WebSocketNotifier notifier;
    private final String nodeId = System.getenv().getOrDefault("NODE_ID", "local");

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            WsClusterBroadcaster.Envelope envelope = broadcaster.decode(message.getBody());
            if (nodeId.equals(envelope.nodeId())) return;
            notifier.deliverLocally(envelope.clientType(), envelope.userId(), envelope.message());
        } catch (Exception e) {
            log.warn("忽略无效 Redis WebSocket 消息：{}", e.toString());
        }
    }
}
