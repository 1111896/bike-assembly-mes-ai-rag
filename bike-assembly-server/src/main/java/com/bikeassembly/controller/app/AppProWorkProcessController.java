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

import java.util.List;

/**
 * 小程序端工序流转接口 — 查询 + 报工，支持 scope=mine|all。
 *
 * 状态机：0=待开始 → 1=进行中 → 2=已完成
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
     * 获取工序流转记录列表。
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
     * 获取单条工序流转记录详情。
     */
    @GetMapping("/{id}")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_VIEW)
    public Result<ProWorkProcessVO> getById(@PathVariable Long id) {
        ProWorkProcessVO vo = proWorkProcessService.getProWorkProcessById(id);
        return Result.success(vo);
    }

    /**
     * POST /app/pro-work-process
     * 新建工序报工记录。操作人由后端根据当前登录用户自动填充。
     */
    @PostMapping
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_CREATE)
    public Result<ProWorkProcessVO> create(@Validated({Default.class, OnCreate.class}) @RequestBody ProWorkProcessDTO dto) {
        // 禁止前端传入 user_id 字段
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
     * 开始工序：将待开始状态变为进行中。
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
     * 完成工序：将进行中状态变为已完成。
     */
    @PutMapping("/{id}/complete")
    @RequirePermission(PermissionConstant.APP_WORK_PROCESS_COMPLETE)
    public Result<ProWorkProcessVO> complete(@PathVariable Long id) {
        log.info("小程序完成工序：processRecordId={}, userId={}", id, BaseContext.getCurrentId());
        ProWorkProcessVO vo = proWorkProcessService.completeProWorkProcess(id);
        return Result.success(vo);
    }
}
