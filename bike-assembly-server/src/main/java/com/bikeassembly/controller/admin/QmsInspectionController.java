package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.IdempotencyRequired;
import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.QmsInspectionDTO;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.QmsInspectionService;
import com.bikeassembly.util.UserContextHelper;
import com.bikeassembly.vo.QmsInspectionVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/admin/qms-inspection")
@Slf4j
public class QmsInspectionController {

    @Autowired
    private QmsInspectionService qmsInspectionService;
    @Autowired
    private UserContextHelper userContextHelper;

    @GetMapping("/list")
    @RequirePermission(PermissionConstant.ADMIN_INSPECTION_VIEW)
    public Result<PageResult<QmsInspectionVO>> list(@RequestParam(defaultValue = "1") Long page,
                                                     @RequestParam(defaultValue = "15") Long size,
                                                     @RequestParam(required = false) String inspectionNo,
                                                     @RequestParam(required = false) String itemName,
                                                     @RequestParam(required = false) String inspector) {
        PageResult<QmsInspectionVO> pageResult = qmsInspectionService.listQmsInspections(page, size, inspectionNo, itemName, inspector, "all");
        return Result.success(pageResult);
    }

    @GetMapping("/{id}")
    @RequirePermission(PermissionConstant.ADMIN_INSPECTION_VIEW)
    public Result<QmsInspectionVO> getById(@PathVariable Long id) {
        QmsInspectionVO vo = qmsInspectionService.getQmsInspectionById(id);
        return Result.success(vo);
    }

    // ==================== 质检状态机操作 ====================

    /**
     * PUT /admin/qms-inspection/{id}/result
     * 录入检验结果：待检(0) → 已录入(1)。
     * 检验人由后端根据当前登录用户自动填充。
     */
    @PutMapping("/{id}/result")
    @RequirePermission(PermissionConstant.ADMIN_INSPECTION_MANAGE)
    @IdempotencyRequired
    public Result<QmsInspectionVO> enterResult(@PathVariable Long id,
                                                @Validated @RequestBody QmsInspectionDTO dto) {
        // 禁止前端传入 user_id 字段
        dto.setInspectorUserId(null);
        String inspectorName = userContextHelper.getCurrentUserDisplayName();
        dto.setInspector(inspectorName);
        dto.setInspectorUserId(userContextHelper.getCurrentUserId());
        if (dto.getInspectionTime() == null) {
            dto.setInspectionTime(LocalDateTime.now());
        }
        log.info("管理端录入检验结果：inspectionId={}, result={}, inspector={}", id, dto.getResult(), inspectorName);
        QmsInspectionVO vo = qmsInspectionService.enterInspectionResult(id, dto);
        return Result.success(vo);
    }

    /**
     * PUT /admin/qms-inspection/{id}/confirm
     * 确认质检：已录入(1) → 已确认(2)，同时联动更新对应工序的质检状态。
     * 这是质检结果生效的唯一入口。禁止通过工序接口直接修改质检状态。
     */
    @PutMapping("/{id}/confirm")
    @RequirePermission(PermissionConstant.ADMIN_INSPECTION_MANAGE)
    @IdempotencyRequired
    public Result<QmsInspectionVO> confirm(@PathVariable Long id) {
        log.info("管理端确认质检：inspectionId={}, userId={}", id, BaseContext.getCurrentId());
        QmsInspectionVO vo = qmsInspectionService.confirmInspection(id);
        return Result.success(vo);
    }
}
