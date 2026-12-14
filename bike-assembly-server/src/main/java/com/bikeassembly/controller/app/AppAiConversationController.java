package com.bikeassembly.controller.app;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.AiQueryDTO;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.AiConversationService;
import com.bikeassembly.vo.AiConversationMessageVO;
import com.bikeassembly.vo.AiConversationVO;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

@RestController
@Validated
@RequestMapping("/app/ai/conversations")
@RequiredArgsConstructor
public class AppAiConversationController {
    private final AiConversationService service;
    @Autowired @Qualifier("aiStreamExecutor")
    private Executor executor;

    @RequirePermission(PermissionConstant.APP_AI_VIEW)
    @GetMapping
    public Result<List<AiConversationVO>> list() {
        return Result.success(service.list(BaseContext.getCurrentId()));
    }

    @RequirePermission(PermissionConstant.APP_AI_VIEW)
    @PostMapping
    public Result<AiConversationVO> create(@Valid @RequestBody CreateRequest request) {
        return Result.success(service.create(BaseContext.getCurrentId(), request.getRetrievalMode()));
    }

    @RequirePermission(PermissionConstant.APP_AI_VIEW)
    @GetMapping("/{id}")
    public Result<AiConversationVO> get(@PathVariable Long id) {
        return Result.success(service.get(BaseContext.getCurrentId(), id));
    }

    @RequirePermission(PermissionConstant.APP_AI_VIEW)
    @PutMapping("/{id}")
    public Result<Void> rename(@PathVariable Long id, @Valid @RequestBody RenameRequest request) {
        service.rename(BaseContext.getCurrentId(), id, request.getTitle());
        return Result.success();
    }

    @RequirePermission(PermissionConstant.APP_AI_VIEW)
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(BaseContext.getCurrentId(), id);
        return Result.success();
    }

    @RequirePermission(PermissionConstant.APP_AI_VIEW)
    @PostMapping(value = "/{id}/messages/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable Long id, @RequestHeader("Idempotency-Key") String key,
                             @Valid @RequestBody AiQueryDTO request, HttpServletResponse response) {
        Long owner = BaseContext.getCurrentId();
        service.require(owner, id);
        String scope = BaseContext.getCurrentDataScope();
        List<String> permissions = BaseContext.getCurrentPermissions();
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        SseEmitter emitter = new SseEmitter(180_000L);
        AtomicBoolean disconnected = new AtomicBoolean();
        emitter.onCompletion(() -> disconnected.set(true));
        emitter.onTimeout(() -> { disconnected.set(true); emitter.complete(); });
        emitter.onError(error -> disconnected.set(true));
        java.util.function.BiConsumer<String, Object> send = (event, data) -> {
            if (disconnected.get()) return;
            try { emitter.send(SseEmitter.event().name(event).data(data)); }
            catch (Exception e) { disconnected.set(true); }
        };
        try {
            executor.execute(() -> {
                BaseContext.setCurrentId(owner);
                BaseContext.setCurrentDataScope(scope);
                BaseContext.setCurrentPermissions(permissions);
                BaseContext.setCurrentClientType("app");
                try {
                    AiConversationMessageVO answer = service.ask(owner, id, key, request,
                            step -> send.accept("step", step), delta -> send.accept("delta", Map.of("text", delta)),
                            accepted -> send.accept("accepted", accepted));
                    send.accept("completed", answer);
                } catch (Exception e) {
                    send.accept("error", Map.of("message", e instanceof IllegalArgumentException || e instanceof IllegalStateException
                            ? e.getMessage() : "请求处理失败，请刷新会话历史确认保存状态"));
                } finally {
                    BaseContext.removeAll();
                    if (!disconnected.get()) emitter.complete();
                }
            });
        } catch (RuntimeException e) {
            send.accept("error", Map.of("message", "AI 服务繁忙，请稍后重试"));
            emitter.complete();
        }
        return emitter;
    }

    @Data
    public static class CreateRequest {
        @NotBlank @Size(max = 16)
        private String retrievalMode = "RAG";
    }

    @Data
    public static class RenameRequest {
        @NotBlank @Size(max = 180)
        private String title;
    }
}
