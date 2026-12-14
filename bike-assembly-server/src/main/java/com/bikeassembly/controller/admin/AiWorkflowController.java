package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.OperLog;
import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.AiWorkflowService;
import com.bikeassembly.service.PermissionService;
import com.bikeassembly.vo.AiWorkflowDefinitionVO;
import com.bikeassembly.vo.AiWorkflowVersionVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin/ai/workflows")
@RequiredArgsConstructor
public class AiWorkflowController {
    private final AiWorkflowService service;
    private final PermissionService permissions;

    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @GetMapping
    public Result<List<AiWorkflowVersionVO>> list(@RequestParam(defaultValue = "false") boolean all) {
        return Result.success(service.list(all && canManage()));
    }

    @RequirePermission(PermissionConstant.ADMIN_AI_KNOWLEDGE_MANAGE)
    @PostMapping("/drafts")
    public Result<AiWorkflowVersionVO> saveDraft(@Valid @RequestBody SaveDraftRequest request) {
        return Result.success(service.saveDraft(request.getName(), request.getRetrievalMode(),
                request.getDefinition(), BaseContext.getCurrentId()));
    }

    @RequirePermission(PermissionConstant.ADMIN_AI_KNOWLEDGE_MANAGE)
    @PostMapping("/validate")
    public Result<Map<String, Object>> validate(@Valid @RequestBody SaveDraftRequest request) {
        List<String> errors = service.validate(request.getDefinition(), request.getRetrievalMode());
        return Result.success(Map.of("valid", errors.isEmpty(), "errors", errors));
    }

    @RequirePermission(PermissionConstant.ADMIN_AI_KNOWLEDGE_MANAGE)
    @PostMapping("/{id}/publish")
    @OperLog(module = "AI 工作流", operType = "发布工作流")
    public Result<AiWorkflowVersionVO> publish(@PathVariable Long id) {
        return Result.success(service.publish(id));
    }

    @RequirePermission(PermissionConstant.ADMIN_AI_KNOWLEDGE_MANAGE)
    @PostMapping("/{id}/restore")
    public Result<AiWorkflowVersionVO> restore(@PathVariable Long id) {
        return Result.success(service.restore(id, BaseContext.getCurrentId()));
    }

    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @GetMapping("/{id}")
    public Result<AiWorkflowVersionVO> get(@PathVariable Long id) {
        AiWorkflowVersionVO version = service.get(id);
        if (!canManage() && !"PUBLISHED".equals(version.getStatus())) return Result.error("只能查看已发布工作流");
        return Result.success(version);
    }

    private boolean canManage() { return permissions.hasPermission(BaseContext.getCurrentId(), PermissionConstant.ADMIN_AI_KNOWLEDGE_MANAGE); }

    @Data
    public static class SaveDraftRequest {
        @NotBlank @Size(max = 100)
        private String name;
        @NotBlank @Size(max = 16)
        private String retrievalMode;
        @Valid
        private AiWorkflowDefinitionVO definition;
    }
}
