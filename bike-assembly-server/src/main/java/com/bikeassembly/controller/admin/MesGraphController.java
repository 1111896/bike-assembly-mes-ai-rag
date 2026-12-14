package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.AiKnowledgeGraphService;
import com.google.common.util.concurrent.RateLimiter;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/admin/graph")
public class MesGraphController {
    private static final RateLimiter QUERY_LIMITER = RateLimiter.create(4.0);
    private final AiKnowledgeGraphService graphService;

    public MesGraphController(AiKnowledgeGraphService graphService) {
        this.graphService = graphService;
    }

    @RequirePermission(PermissionConstant.ADMIN_BOM_VIEW)
    @GetMapping("/bom/{itemId}")
    public ResponseEntity<Result<AiKnowledgeGraphService.MesGraphContext>> bom(
            @PathVariable @Positive Long itemId) {
        return query("BOM", itemId);
    }

    @RequirePermission(PermissionConstant.ADMIN_ROUTE_VIEW)
    @GetMapping("/route/{routeId}")
    public ResponseEntity<Result<AiKnowledgeGraphService.MesGraphContext>> route(
            @PathVariable @Positive Long routeId) {
        return query("ROUTE", routeId);
    }

    @RequirePermission(PermissionConstant.ADMIN_WORK_ORDER_VIEW)
    @GetMapping("/work-order/{workOrderId}")
    public ResponseEntity<Result<AiKnowledgeGraphService.MesGraphContext>> workOrder(
            @PathVariable @Positive Long workOrderId) {
        return query("WORK_ORDER", workOrderId);
    }

    private ResponseEntity<Result<AiKnowledgeGraphService.MesGraphContext>> query(String kind, Long id) {
        if (!QUERY_LIMITER.tryAcquire()) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Result.error("图谱查询繁忙，请稍后重试"));
        }
        return ResponseEntity.ok(Result.success(
                graphService.queryMesRelations(kind, id, BaseContext.getCurrentId())));
    }
}
