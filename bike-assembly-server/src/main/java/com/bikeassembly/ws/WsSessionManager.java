package com.bikeassembly.ws;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * WebSocket 会话注册表：按 clientType + userId 管理连接。
 * <p>
 * 单实例部署使用内存；多实例部署需配合 Redis Pub/Sub 广播（预留扩展点）。
 */
@Component
@Slf4j
public class WsSessionManager {

    /** key = clientType:userId，value = 该用户的连接集合 */
    private final ConcurrentMap<String, Set<WebSocketSession>> sessions = new ConcurrentHashMap<>();

    private String key(String clientType, Long userId) {
        return clientType + ":" + userId;
    }

    public void add(String clientType, Long userId, WebSocketSession session) {
        sessions.computeIfAbsent(key(clientType, userId), k -> new CopyOnWriteArraySet<>())
                .add(session);
        log.debug("WS 连接建立：clientType={}, userId={}, total={}",
                clientType, userId, sessions.values().stream().mapToInt(Set::size).sum());
    }

    public void remove(String clientType, Long userId, WebSocketSession session) {
        Set<WebSocketSession> userSessions = sessions.get(key(clientType, userId));
        if (userSessions != null) {
            userSessions.remove(session);
            if (userSessions.isEmpty()) {
                sessions.remove(key(clientType, userId));
            }
        }
    }

    /** 获取指定用户（app 端）的连接 */
    public List<WebSocketSession> getSessions(String clientType, Long userId) {
        Set<WebSocketSession> userSessions = sessions.get(key(clientType, userId));
        return userSessions == null ? new ArrayList<>() : new ArrayList<>(userSessions);
    }

    /** 获取某客户端类型（如 admin）的全部连接 */
    public List<WebSocketSession> getAllByClientType(String clientType) {
        List<WebSocketSession> result = new ArrayList<>();
        String prefix = clientType + ":";
        sessions.forEach((k, v) -> {
            if (k.startsWith(prefix)) {
                result.addAll(v);
            }
        });
        return result;
    }

    /** 关闭并移除指定会话 */
    public void closeAndRemove(String clientType, Long userId, WebSocketSession session) {
        remove(clientType, userId, session);
        try {
            if (session.isOpen()) {
                session.close();
            }
        } catch (IOException e) {
            log.debug("关闭 WS 会话异常：{}", e.getMessage());
        }
    }
}
