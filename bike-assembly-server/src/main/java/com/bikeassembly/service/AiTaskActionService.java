package com.bikeassembly.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.entity.*;
import com.bikeassembly.mapper.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AiTaskActionService {
    private final AiTaskService tasks;
    private final AiTaskActionMapper actions;
    private final ProWorkOrderMapper orders;
    private final ProWorkOrderService orderService;
    private final AiPlanService plans;
    private final PermissionService permissions;
    private final DataScopeService scopes;
    private final ObjectMapper json;
    private final AiTaskMapper taskMapper;
    private final AiTaskAccessService access;

    public List<AiTaskAction> list(Long owner, String taskId) {
        tasks.require(owner, taskId);
        return actions.selectList(new LambdaQueryWrapper<AiTaskAction>().eq(AiTaskAction::getOwnerId, owner)
                .eq(AiTaskAction::getTaskId, taskId).orderByDesc(AiTaskAction::getCreatedAt));
    }
    @Transactional
    public AiTaskAction preview(Long owner, String taskId, String operation, Long workOrderId, String reason) {
        access.refresh(owner);
        var task = tasks.require(owner, taskId);
        if (!Set.of("COMPLETED", "NEEDS_REVIEW", "DEGRADED", "FALLBACK").contains(task.getStatus())) throw new IllegalArgumentException("任务尚无可审查结果");
        checkPermission(owner, operation);
        if (reason == null || reason.isBlank() || reason.length() > 1000) throw new IllegalArgumentException("请填写操作依据（最多 1000 字）");
        var row = new AiTaskAction(); row.setActionId(UUID.randomUUID().toString()); row.setOwnerId(owner); row.setTaskId(taskId);
        row.setOperation(operation); row.setReason(reason); row.setStatus("PENDING_CONFIRMATION"); row.setCreatedAt(LocalDateTime.now(java.time.ZoneId.of("Asia/Shanghai")));
        if ("PLAN_CONFIRM".equals(operation)) {
            var plan = task.getPlanId() == null ? null : plans.get(task.getPlanId());
            if (plan == null || !"PENDING_CONFIRMATION".equals(plan.getStatus())) throw new IllegalArgumentException("没有待确认的排产建议");
            row.setTarget("排产建议 " + task.getPlanId()); row.setExpectedStatus(plan.getStatus());
            row.setImpact("仅保存采纳记录，不自动调整工单、库存或排程。影响工单：" + String.join("、", plan.getAffectedOrders()).substring(0, Math.min(200, String.join("、", plan.getAffectedOrders()).length())));
        } else {
            var order = workOrderId == null ? null : orders.lockForAiApproval(workOrderId);
            checkScope(owner, order); checkState(operation, order);
            row.setWorkOrderId(workOrderId); row.setExpectedVersion(order.getVersion()); row.setExpectedStatus(order.getStatus());
            row.setTarget("工单 " + order.getWorkOrderNo());
            row.setImpact("WORK_ORDER_PAUSE".equals(operation) ? "工单由执行中变为已暂停，后续生产操作受状态机限制。" : "工单由已暂停恢复为执行中，允许后续生产操作。");
        }
        actions.insert(row); return row;
    }
    @Transactional(rollbackFor = Exception.class)
    public AiTaskAction confirm(Long owner, String taskId, String actionId) {
        access.refresh(owner);
        var task = tasks.require(owner, taskId);
        var action = actions.lockOwned(actionId, owner);
        if (action == null || !taskId.equals(action.getTaskId())) throw new IllegalArgumentException("操作不存在或无权访问");
        checkPermission(owner, action.getOperation());
        ProWorkOrder order = null;
        if (!"PLAN_CONFIRM".equals(action.getOperation())) {
            order = orders.lockForAiApproval(action.getWorkOrderId()); checkScope(owner, order);
        }
        // The saved response and state change commit in the same transaction; replays never execute twice.
        if ("CONFIRMED".equals(action.getStatus())) return action;
        if (!"PENDING_CONFIRMATION".equals(action.getStatus())) throw new IllegalArgumentException("操作已处理");
        Object result;
        if (order != null) {
            if (!Objects.equals(action.getExpectedVersion(), order.getVersion()) || !Objects.equals(action.getExpectedStatus(), order.getStatus()))
                throw new IllegalStateException("工单状态或版本已变化，请重新预览并确认");
            checkState(action.getOperation(), order);
        }
        String previousKey = BaseContext.getIdempotencyKey();
        try {
            BaseContext.setIdempotencyKey("ai-action-" + actionId);
            result = switch (action.getOperation()) {
                case "PLAN_CONFIRM" -> plans.confirm(task.getPlanId());
                case "WORK_ORDER_PAUSE" -> orderService.pauseWorkOrder(action.getWorkOrderId());
                case "WORK_ORDER_RESUME" -> orderService.resumeWorkOrder(action.getWorkOrderId());
                default -> throw new IllegalArgumentException("不支持的操作");
            };
        } finally { BaseContext.setIdempotencyKey(previousKey); }
        try { action.setResultJson(json.writeValueAsString(result)); } catch (Exception e) { throw new IllegalStateException("操作审计保存失败", e); }
        action.setStatus("CONFIRMED"); action.setConfirmedAt(LocalDateTime.now(java.time.ZoneId.of("Asia/Shanghai"))); actions.updateById(action);
        if ("PLAN_CONFIRM".equals(action.getOperation())) {
            taskMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<AiTask>()
                    .eq(AiTask::getTaskId, taskId).eq(AiTask::getStatus, "NEEDS_REVIEW")
                    .set(AiTask::getStatus, "COMPLETED").set(AiTask::getUpdatedAt, LocalDateTime.now(java.time.ZoneId.of("Asia/Shanghai"))));
        }
        return action;
    }
    private void checkPermission(Long owner, String operation) {
        String permission = switch (operation) {
            case "PLAN_CONFIRM" -> PermissionConstant.ADMIN_AI_PLAN_CONFIRM;
            case "WORK_ORDER_PAUSE" -> PermissionConstant.ADMIN_WORK_ORDER_PAUSE;
            case "WORK_ORDER_RESUME" -> PermissionConstant.ADMIN_WORK_ORDER_RESUME;
            default -> throw new IllegalArgumentException("不支持的操作");
        };
        if (!permissions.hasPermission(owner, permission)) throw new IllegalArgumentException("没有执行该业务操作的权限");
    }
    private void checkScope(Long owner, ProWorkOrder order) {
        var scope = scopes.resolve(owner);
        if (order == null || !(scope.all() || scope.department() && scope.unitIds().contains(order.getWorkUnitId())
                || "SELF".equals(scope.name()) && Objects.equals(owner, order.getAssigneeUserId()))) throw new IllegalArgumentException("工单不存在或超出数据范围");
    }
    private void checkState(String operation, ProWorkOrder order) {
        if (!("WORK_ORDER_PAUSE".equals(operation) && "1".equals(order.getStatus()) || "WORK_ORDER_RESUME".equals(operation) && "5".equals(order.getStatus())))
            throw new IllegalArgumentException("当前工单状态不支持该操作");
    }
}
