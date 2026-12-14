package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.annotation.OperLog;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.AiMesGraphSyncService;
import com.bikeassembly.service.AiKnowledgeGraphService;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.List;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import com.google.common.util.concurrent.RateLimiter;

@RestController
@Validated
@RequestMapping("/admin/ai/graph")
@RequiredArgsConstructor
public class AiGraphController {
    private static final RateLimiter GRAPH_SEARCH_LIMITER = RateLimiter.create(4.0);
    private final AiKnowledgeGraphService graphService;
    private final AiMesGraphSyncService graphSyncService;

    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @GetMapping("/health")
    public Result<AiKnowledgeGraphService.GraphHealth> health() {
        return Result.success(graphService.health());
    }

    @RequirePermission(PermissionConstant.ADMIN_AI_KNOWLEDGE_MANAGE)
    @PostMapping("/sync-mes")
    @OperLog(module = "AI 知识图谱", operType = "同步 MES 主数据")
    public Result<AiMesGraphSyncService.GraphSyncResult> syncMes() {
        try {
            return Result.success(graphSyncService.sync());
        } catch (IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @GetMapping("/search")
    public ResponseEntity<Result<AiKnowledgeGraphService.GraphContext>> search(
            @RequestParam @Size(min = 2, max = 120) String q,
            @RequestParam(defaultValue = "ALL") @Pattern(regexp = "ALL|PUBLIC|PRIVATE") String scope) {
        if (!GRAPH_SEARCH_LIMITER.tryAcquire()) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Result.error("图谱查询繁忙，请稍后重试"));
        }
        return ResponseEntity.ok(Result.success(graphService.search(q, BaseContext.getCurrentId(), scope)));
    }

    @RequirePermission(PermissionConstant.ADMIN_AI_KNOWLEDGE_MANAGE)
    @GetMapping("/review-queue")
    public Result<List<com.bikeassembly.vo.KnowledgeGraphEdgeVO>> reviewQueue() {
        return Result.success(graphService.pending(BaseContext.getCurrentId()));
    }

    @RequirePermission(PermissionConstant.ADMIN_AI_KNOWLEDGE_MANAGE)
    @PutMapping("/relations/{relationId}/review")
    @OperLog(module = "AI 知识图谱", operType = "审核知识关系")
    public Result<Void> review(@PathVariable String relationId, @RequestBody ReviewRequest request) {
        if (request == null || (!"APPROVED".equals(request.status)
                && !"REJECTED".equals(request.status))) {
            return Result.error("审核结果只能为 APPROVED 或 REJECTED");
        }
        boolean updated = graphService.review(relationId, BaseContext.getCurrentId(), request.status);
        return updated ? Result.success() : Result.error("关系不存在、已审核或无权操作");
    }

    @lombok.Data
    public static class ReviewRequest {
        private String status;
    }
}
