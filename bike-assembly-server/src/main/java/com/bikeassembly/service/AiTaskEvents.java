package com.bikeassembly.service;

import com.bikeassembly.context.BaseContext;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class AiTaskEvents {
    private final AiTaskService tasks;
    private final ConcurrentHashMap<String, Subscription> subscribers = new ConcurrentHashMap<>();
    private record Subscription(Long owner, String taskId, SseEmitter emitter) {}
    public SseEmitter subscribe(Long owner, String taskId) {
        tasks.require(owner, taskId);
        if (subscribers.size() >= 200 || subscribers.values().stream().filter(s -> owner.equals(s.owner())).count() >= 3)
            throw new IllegalStateException("任务订阅过多，请关闭其他任务详情");
        var emitter = new SseEmitter(60_000L); String id = UUID.randomUUID().toString();
        emitter.onCompletion(() -> subscribers.remove(id)); emitter.onTimeout(() -> { subscribers.remove(id); emitter.complete(); }); emitter.onError(e -> subscribers.remove(id));
        subscribers.put(id, new Subscription(owner, taskId, emitter)); return emitter;
    }
    @Scheduled(fixedDelay = 1000)
    public void publish() {
        subscribers.forEach((id, sub) -> {
            try {
                BaseContext.setCurrentId(sub.owner());
                var task = tasks.get(sub.owner(), sub.taskId());
                sub.emitter().send(SseEmitter.event().name("snapshot").id(task.getUpdatedAt().toString()).data(task));
                if (AiTaskService.terminal(task.getStatus())) { subscribers.remove(id); sub.emitter().complete(); }
            } catch (Exception e) { subscribers.remove(id); sub.emitter().completeWithError(e); }
            finally { BaseContext.removeAll(); }
        });
    }
}
