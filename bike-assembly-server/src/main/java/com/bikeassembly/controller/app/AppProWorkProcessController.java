package com.bikeassembly.controller.app;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.ProWorkProcessDTO;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.exception.ForbiddenException;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.IdempotencyService;
import com.bikeassembly.service.PermissionService;
import com.bikeassembly.service.ProWorkProcessService;
import com.bikeassembly.util.UserContextHelper;
import com.bikeassembly.validation.OnCreate;
import com.bikeassembly.vo.ProWorkProcessVO;
import jakarta.validation.groups.Default;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * 小程序端工序流转接口 — 查询 + 报工 + 返工。
 */
@RestController
@RequestMapping("/app/pro-work-process")
@Slf4j
public class AppProWorkProcessController {

    @Autowired
    private ProWorkProcessService proWorkProcessService;
    @Autowired
    private PermissionService permissionService;
    @Autowired
    private UserContextHelper userContextHelper;
    @Autowired
    private IdempotencyService idempotencyService;

    /**
     * GET /app/pro-work-process/list
     */
    @GetMapping("/list")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_VIEW)
    public Result<List<ProWorkProcessVO>> list(@RequestParam(defaultValue = "mine") String scope) {
        if ("all".equals(scope)) {
            if (!permissionService.hasPermission(BaseContext.getCurrentId(),
                    PermissionConstant.APP_WORK_PROCESS_VIEW_ALL)) {
                throw new ForbiddenException(MessageConstant.PERMISSION_DENIED);
            }
        }
        PageResult<ProWorkProcessVO> pageResult = proWorkProcessService.listProWorkProcesses(1L, 9999L, scope);
        return Result.success(pageResult.getRecords());
    }

    /**
     * GET /app/pro-work-process/{id}
     * 含归属校验：非 view-all 用户只能查看自己工单的工序。
     */
    @GetMapping("/{id}")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_VIEW)
    public Result<ProWorkProcessVO> getById(@PathVariable Long id) {
        ProWorkProcessVO vo = proWorkProcessService.getProWorkProcessById(id);
        // 归属校验：检查工序所属工单是否指派给当前用户
        if (!permissionService.hasPermission(BaseContext.getCurrentId(),
                PermissionConstant.APP_WORK_PROCESS_VIEW_ALL)) {
            proWorkProcessService.validateProcessOwnershipForRead(id);
        }
        return Result.success(vo);
    }

    /**
     * POST /app/pro-work-process
     * 新建工序报工记录。
     */
    @PostMapping
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_CREATE)
    public Result<ProWorkProcessVO> create(@Validated({Default.class, OnCreate.class}) @RequestBody ProWorkProcessDTO dto) {
        throw new BaseException("生产工序由工单下达自动生成，不支持手工创建");
    }

    /**
     * PUT /app/pro-work-process/{id}/start
     * 开始工序：READY → IN_PROGRESS。
     */
    @PutMapping("/{id}/start")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_START)
    public Result<ProWorkProcessVO> start(@PathVariable Long id) {
        log.info("小程序开始工序：processRecordId={}, userId={}", id, BaseContext.getCurrentId());
        ProWorkProcessVO vo = proWorkProcessService.startProWorkProcess(id);
        return Result.success(vo);
    }

    /**
     * PUT /app/pro-work-process/{id}/complete
     * 完成工序（旧接口兼容）：进行中 → 已完成。
     * @deprecated 请使用 /report 或 /report-complete
     */
    @PutMapping("/{id}/complete")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_COMPLETE)
    public Result<ProWorkProcessVO> complete(@PathVariable Long id) {
        log.info("小程序完成工序：processRecordId={}, userId={}", id, BaseContext.getCurrentId());
        throw new com.bikeassembly.exception.BaseException("该接口已废弃，请使用统一报工接口 PUT /app/pro-work-process/{id}/report");
    }

    // ==================== 状态机新端点 ====================

    /**
     * PUT /app/pro-work-process/{id}/report
     * 统一报工入口：后端自动判断是否需要质检。
     * - 无需质检工序：IN_PROGRESS → COMPLETED
     * - 需质检工序：IN_PROGRESS → WAIT_INSPECTION + 自动创建质检单
     * 请求参数：reportQty（必填），qcResultNote（选填）
     * 请求头：X-Idempotency-Key（必填，幂等键）
     */
    @PutMapping("/{id}/report")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_REPORT)
    public Result<ProWorkProcessVO> report(@PathVariable Long id,
                                            @RequestParam BigDecimal reportQty,
                                            @RequestParam(required = false) String qcResultNote,
                                            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey) {
        // 一、幂等键必填校验
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BaseException("缺少报工幂等键，请重新打开报工页面");
        }
        if (idempotencyKey.length() > 128) {
            throw new BaseException("报工幂等键过长");
        }

        log.info("小程序统一报工：processRecordId={}, reportQty={}, idempotencyKey={}", id, reportQty, idempotencyKey);

        // 二、生成请求摘要
        String requestHash = buildReportRequestHash(id, reportQty, qcResultNote);

        // 三、调用幂等服务尝试占位
        Long currentUserId = BaseContext.getCurrentId();
        long acquireResult = idempotencyService.tryAcquire(
                idempotencyKey, "WORK_PROCESS", "report", requestHash, currentUserId);

        // 3a. 同 key 不同内容 → 幂等键冲突
        if (acquireResult == -2) {
            throw new BaseException("该报工幂等键已被其他请求使用，请重新打开报工页面");
        }

        // 3b. 同 key 同内容 → 重复请求（处理中或已成功）
        if (acquireResult == -1) {
            String existingResponse = idempotencyService.getExistingResponse(
                    idempotencyKey, "WORK_PROCESS", "report");
            if (existingResponse != null) {
                // 已成功：返回当前工序最新数据
                Long businessId = Long.valueOf(existingResponse);
                ProWorkProcessVO vo = proWorkProcessService.getProWorkProcessById(businessId);
                log.info("幂等返回已成功报工：processRecordId={}, idempotencyKey={}", businessId, idempotencyKey);
                return Result.success(vo);
            }
            // 处理中
            throw new BaseException("相同报工请求正在处理中，请勿重复提交");
        }

        // 3c. 占位成功（acquireResult > 0），执行原有统一报工逻辑
        long recordId = acquireResult;
        try {
            ProWorkProcessVO vo = proWorkProcessService.unifiedReport(id, reportQty, qcResultNote);
            // 标记成功，以 processRecordId 作为 businessId 和 responseData
            idempotencyService.markSuccess(recordId, vo.getProcessRecordId(),
                    vo.getProcessRecordId().toString());
            return Result.success(vo);
        } catch (Exception e) {
            log.error("报工失败：processRecordId={}, idempotencyKey={}", id, idempotencyKey, e);
            try {
                int errorCode = (e instanceof BaseException) ? ((BaseException) e).getCode() : 0;
                String errorMsg = e.getMessage() != null ? e.getMessage() : "未知错误";
                idempotencyService.markFailure(recordId, errorCode, errorMsg);
            } catch (Exception markEx) {
                log.error("标记幂等记录失败失败：recordId={}", recordId, markEx);
            }
            // 业务异常必须继续抛出，让全局异常处理器处理
            throw e;
        }
    }

    // ==================== 辅助方法 ====================

    /**
     * 为报工请求生成稳定的 SHA-256 请求摘要。
     * 摘要包含：工序记录 id、报工数量（标准化）、质检备注（trim + null→""）。
     * 同一组参数始终生成相同摘要。
     */
    private String buildReportRequestHash(Long processRecordId, BigDecimal reportQty, String qcResultNote) {
        String normalizedQty = reportQty.stripTrailingZeros().toPlainString();
        String normalizedNote = qcResultNote == null ? "" : qcResultNote.trim();
        String raw = processRecordId + "|" + normalizedQty + "|" + normalizedNote;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new BaseException("系统错误：SHA-256 算法不可用");
        }
    }

    /**
     * PUT /app/pro-work-process/{id}/report-complete
     * 报工完成（无需质检）：IN_PROGRESS → COMPLETED。
     */
    @PutMapping("/{id}/report-complete")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_REPORT)
    public Result<ProWorkProcessVO> reportComplete(@PathVariable Long id,
                                                    @RequestParam BigDecimal reportQty) {
        throw new com.bikeassembly.exception.BaseException("该接口已废弃，请使用统一报工接口 PUT /app/pro-work-process/{id}/report");
    }

    /**
     * PUT /app/pro-work-process/{id}/rework-start
     * 发起返工：REJECTED → REWORK。
     */
    @PutMapping("/{id}/rework-start")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_REWORK_START)
    public Result<ProWorkProcessVO> reworkStart(@PathVariable Long id) {
        log.info("小程序发起返工：processRecordId={}", id);
        ProWorkProcessVO vo = proWorkProcessService.reworkStart(id);
        return Result.success(vo);
    }

    /**
     * PUT /app/pro-work-process/{id}/rework-complete
     * 返工完成：REWORK → WAIT_INSPECTION（必须复检）。
     * 不累加报工数量，只更新状态和生成复检任务。
     */
    @PutMapping("/{id}/rework-complete")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_REWORK_COMPLETE)
    public Result<ProWorkProcessVO> reworkComplete(@PathVariable Long id) {
        log.info("小程序返工完成：processRecordId={}", id);
        ProWorkProcessVO vo = proWorkProcessService.reworkComplete(id);
        return Result.success(vo);
    }
}
