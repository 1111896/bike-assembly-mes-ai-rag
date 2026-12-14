package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.*;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.AiTaskRequest;
import com.bikeassembly.entity.*;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.*;
import com.bikeassembly.vo.AiTaskVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.List;

@RestController
@RequestMapping("/admin/ai")
@RequiredArgsConstructor
public class AiTaskController {
    private final AiTaskService tasks;
    private final AiTaskActionService actions;
    private final AiTaskEvents events;
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @GetMapping("/workspaces") public Result<List<AiWorkspace>> workspaces() { return Result.success(tasks.workspaces(owner())); }
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @PostMapping("/workspaces") public Result<AiWorkspace> createWorkspace(@Valid @RequestBody WorkspaceRequest body) { return Result.success(tasks.saveWorkspace(owner(), null, body.getName(), body.getContext())); }
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @PutMapping("/workspaces/{id}") public Result<AiWorkspace> updateWorkspace(@PathVariable Long id, @Valid @RequestBody WorkspaceRequest body) { return Result.success(tasks.saveWorkspace(owner(), id, body.getName(), body.getContext())); }
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @GetMapping("/tasks") public Result<List<AiTaskVO>> list() { return Result.success(tasks.list(owner())); }
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @PostMapping("/tasks") public Result<AiTaskVO> create(@RequestHeader("Idempotency-Key") String key, @Valid @RequestBody AiTaskRequest body) { return Result.success(tasks.create(owner(), key, body)); }
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @GetMapping("/tasks/{id}") public Result<AiTaskVO> get(@PathVariable String id) { return Result.success(tasks.get(owner(), id)); }
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @PostMapping("/tasks/{id}/cancel") public Result<AiTaskVO> cancel(@PathVariable String id) { return Result.success(tasks.cancel(owner(), id)); }
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @PostMapping("/tasks/{id}/retry") public Result<AiTaskVO> retry(@PathVariable String id, @RequestHeader("Idempotency-Key") String key) { return Result.success(tasks.retry(owner(), id, key)); }
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @GetMapping(value = "/tasks/{id}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(@PathVariable String id, jakarta.servlet.http.HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-cache"); response.setHeader("X-Accel-Buffering", "no"); return events.subscribe(owner(), id);
    }
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @GetMapping("/tasks/{id}/artifacts") public Result<List<AiTaskVO.Artifact>> artifacts(@PathVariable String id) { return Result.success(tasks.get(owner(), id).getArtifacts()); }
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @GetMapping("/tasks/{id}/actions") public Result<List<AiTaskAction>> actions(@PathVariable String id) { return Result.success(actions.list(owner(), id)); }
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @PostMapping("/tasks/{id}/actions/preview")
    @OperLog(module = "AI 工作台", operType = "预览业务操作")
    public Result<AiTaskAction> preview(@PathVariable String id, @Valid @RequestBody ActionRequest body) { return Result.success(actions.preview(owner(), id, body.getOperation(), body.getWorkOrderId(), body.getReason())); }
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @PostMapping("/tasks/{id}/actions/{actionId}/confirm")
    @OperLog(module = "AI 工作台", operType = "确认业务操作")
    public Result<AiTaskAction> confirm(@PathVariable String id, @PathVariable String actionId) { return Result.success(actions.confirm(owner(), id, actionId)); }
    private Long owner() { return BaseContext.getCurrentId(); }
    @Data public static class WorkspaceRequest { @NotBlank @Size(max = 80) private String name; @NotNull @Size(max = 600) private String context = ""; }
    @Data public static class ActionRequest {
        @NotBlank @Pattern(regexp = "PLAN_CONFIRM|WORK_ORDER_PAUSE|WORK_ORDER_RESUME") private String operation;
        @Positive private Long workOrderId;
        @NotBlank @Size(max = 1000) private String reason;
    }
}
