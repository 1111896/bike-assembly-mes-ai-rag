package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.dto.ProWorkProcessDTO;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.ProWorkProcessService;
import com.bikeassembly.validation.OnCreate;
import com.bikeassembly.vo.ProWorkProcessVO;
import jakarta.validation.groups.Default;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/admin/pro-work-process")
@Slf4j
public class ProWorkProcessController {

    @Autowired
    private ProWorkProcessService proWorkProcessService;

    @GetMapping("/list")
    public Result<PageResult<ProWorkProcessVO>> list(@RequestParam(defaultValue = "1") Long page,
                                                      @RequestParam(defaultValue = "15") Long size) {
        PageResult<ProWorkProcessVO> pageResult = proWorkProcessService.listProWorkProcesses(page, size, null);
        return Result.success(pageResult);
    }

    @GetMapping("/{id}")
    public Result<ProWorkProcessVO> getById(@PathVariable Long id) {
        ProWorkProcessVO vo = proWorkProcessService.getProWorkProcessById(id);
        return Result.success(vo);
    }

    @PostMapping
    public Result<ProWorkProcessVO> save(@Validated({Default.class, OnCreate.class}) @RequestBody ProWorkProcessDTO dto) {
        ProWorkProcessVO vo = proWorkProcessService.saveProWorkProcess(dto);
        return Result.success(vo);
    }

    @PutMapping("/{id}")
    public Result<ProWorkProcessVO> update(@PathVariable Long id, @Validated @RequestBody ProWorkProcessDTO dto) {
        ProWorkProcessVO vo = proWorkProcessService.updateProWorkProcess(id, dto);
        return Result.success(vo);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        proWorkProcessService.deleteProWorkProcess(id);
        return Result.success();
    }

    // ==================== 状态机操作 ====================

    /**
     * PUT /admin/pro-work-process/{id}/qc-pass
     * 质检通过。
     */
    @PutMapping("/{id}/qc-pass")
    @RequirePermission(PermissionConstant.ADMIN_WORK_PROCESS_QC_PASS)
    public Result<ProWorkProcessVO> qcPass(@PathVariable Long id,
                                           @RequestParam(required = false) String qcNote) {
        log.info("管理端质检通过：processRecordId={}", id);
        ProWorkProcessVO vo = proWorkProcessService.qcPass(id, qcNote);
        return Result.success(vo);
    }

    /**
     * PUT /admin/pro-work-process/{id}/qc-fail
     * 质检驳回。
     */
    @PutMapping("/{id}/qc-fail")
    @RequirePermission(PermissionConstant.ADMIN_WORK_PROCESS_QC_FAIL)
    public Result<ProWorkProcessVO> qcFail(@PathVariable Long id,
                                           @RequestParam(required = false) String qcNote) {
        log.info("管理端质检驳回：processRecordId={}", id);
        ProWorkProcessVO vo = proWorkProcessService.qcFail(id, qcNote);
        return Result.success(vo);
    }

    /**
     * PUT /admin/pro-work-process/{id}/rework-start
     * 开始返工。
     */
    @PutMapping("/{id}/rework-start")
    @RequirePermission(PermissionConstant.ADMIN_WORK_PROCESS_REWORK)
    public Result<ProWorkProcessVO> reworkStart(@PathVariable Long id) {
        log.info("管理端发起返工：processRecordId={}", id);
        ProWorkProcessVO vo = proWorkProcessService.reworkStart(id);
        return Result.success(vo);
    }

    /**
     * PUT /admin/pro-work-process/{id}/rework-complete
     * 返工完成。
     */
    @PutMapping("/{id}/rework-complete")
    @RequirePermission(PermissionConstant.ADMIN_WORK_PROCESS_REWORK)
    public Result<ProWorkProcessVO> reworkComplete(@PathVariable Long id,
                                                    @RequestParam(required = false) BigDecimal reportQty) {
        log.info("管理端返工完成：processRecordId={}", id);
        ProWorkProcessVO vo = proWorkProcessService.reworkComplete(id, reportQty);
        return Result.success(vo);
    }

    /**
     * PUT /admin/pro-work-process/{id}/skip
     * 跳过工序。
     */
    @PutMapping("/{id}/skip")
    @RequirePermission(PermissionConstant.ADMIN_WORK_PROCESS_SKIP)
    public Result<ProWorkProcessVO> skip(@PathVariable Long id,
                                         @RequestParam(required = false) String remark) {
        log.info("管理端跳过工序：processRecordId={}, remark={}", id, remark);
        ProWorkProcessVO vo = proWorkProcessService.skipProcess(id, remark);
        return Result.success(vo);
    }

    /**
     * PUT /admin/pro-work-process/{id}/cancel
     * 取消工序。
     */
    @PutMapping("/{id}/cancel")
    @RequirePermission(PermissionConstant.ADMIN_WORK_PROCESS_CANCEL)
    public Result<ProWorkProcessVO> cancel(@PathVariable Long id,
                                            @RequestParam(required = false) String remark) {
        log.info("管理端取消工序：processRecordId={}, remark={}", id, remark);
        ProWorkProcessVO vo = proWorkProcessService.cancelProcess(id, remark);
        return Result.success(vo);
    }
}
