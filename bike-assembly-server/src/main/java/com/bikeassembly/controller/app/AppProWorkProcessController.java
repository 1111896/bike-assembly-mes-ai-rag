package com.bikeassembly.controller.app;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.ProWorkProcessDTO;
import com.bikeassembly.exception.ForbiddenException;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.result.Result;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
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
     */
    @GetMapping("/{id}")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_VIEW)
    public Result<ProWorkProcessVO> getById(@PathVariable Long id) {
        ProWorkProcessVO vo = proWorkProcessService.getProWorkProcessById(id);
        return Result.success(vo);
    }

    /**
     * POST /app/pro-work-process
     * 新建工序报工记录。
     */
    @PostMapping
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_CREATE)
    public Result<ProWorkProcessVO> create(@Validated({Default.class, OnCreate.class}) @RequestBody ProWorkProcessDTO dto) {
        dto.setOperatorUserId(null);
        String operatorName = userContextHelper.getCurrentUserDisplayName();
        dto.setOperator(operatorName);
        dto.setOperatorUserId(userContextHelper.getCurrentUserId());
        log.info("小程序新建工序报工：workOrderId={}, processId={}, operator={}",
                dto.getWorkOrderId(), dto.getProcessId(), operatorName);
        ProWorkProcessVO vo = proWorkProcessService.saveProWorkProcess(dto);
        return Result.success(vo);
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
        ProWorkProcessVO vo = proWorkProcessService.completeProWorkProcess(id);
        return Result.success(vo);
    }

    // ==================== 状态机新端点 ====================

    /**
     * PUT /app/pro-work-process/{id}/report
     * 报工并送检：IN_PROGRESS → WAIT_INSPECTION。
     * 请求参数：reportQty（必填），qcResultNote（选填）
     */
    @PutMapping("/{id}/report")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_REPORT)
    public Result<ProWorkProcessVO> report(@PathVariable Long id,
                                            @RequestParam BigDecimal reportQty,
                                            @RequestParam(required = false) String qcResultNote) {
        log.info("小程序报工送检：processRecordId={}, reportQty={}", id, reportQty);
        ProWorkProcessVO vo = proWorkProcessService.reportWithInspection(id, reportQty, qcResultNote);
        return Result.success(vo);
    }

    /**
     * PUT /app/pro-work-process/{id}/report-complete
     * 报工完成（无需质检）：IN_PROGRESS → COMPLETED。
     */
    @PutMapping("/{id}/report-complete")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_REPORT)
    public Result<ProWorkProcessVO> reportComplete(@PathVariable Long id,
                                                    @RequestParam BigDecimal reportQty) {
        log.info("小程序报工完成：processRecordId={}, reportQty={}", id, reportQty);
        ProWorkProcessVO vo = proWorkProcessService.reportComplete(id, reportQty);
        return Result.success(vo);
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
     */
    @PutMapping("/{id}/rework-complete")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_REWORK_COMPLETE)
    public Result<ProWorkProcessVO> reworkComplete(@PathVariable Long id,
                                                    @RequestParam BigDecimal reportQty) {
        log.info("小程序返工完成：processRecordId={}, reportQty={}", id, reportQty);
        ProWorkProcessVO vo = proWorkProcessService.reworkComplete(id, reportQty);
        return Result.success(vo);
    }
}
