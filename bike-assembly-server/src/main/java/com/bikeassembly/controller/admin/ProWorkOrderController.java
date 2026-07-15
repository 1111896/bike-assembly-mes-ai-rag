package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.dto.ProWorkOrderDTO;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.ProWorkOrderService;
import com.bikeassembly.validation.OnCreate;
import com.bikeassembly.vo.ProWorkOrderVO;
import com.bikeassembly.vo.SimpleUserVO;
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

import java.util.List;

@RestController
@RequestMapping("/admin/pro-work-order")
@Slf4j
public class ProWorkOrderController {

    @Autowired
    private ProWorkOrderService proWorkOrderService;

    @GetMapping("/list")
    public Result<PageResult<ProWorkOrderVO>> list(@RequestParam(defaultValue = "1") Long page,
                                                    @RequestParam(defaultValue = "15") Long size,
                                                    @RequestParam(required = false) String orderNo,
                                                    @RequestParam(required = false) String productName) {
        PageResult<ProWorkOrderVO> pageResult = proWorkOrderService.listProWorkOrders(page, size, orderNo, productName, null);
        return Result.success(pageResult);
    }

    @GetMapping("/{id}")
    public Result<ProWorkOrderVO> getById(@PathVariable Long id) {
        ProWorkOrderVO vo = proWorkOrderService.getProWorkOrderById(id);
        return Result.success(vo);
    }

    @PostMapping
    public Result<ProWorkOrderVO> save(@Validated({Default.class, OnCreate.class}) @RequestBody ProWorkOrderDTO dto) {
        ProWorkOrderVO vo = proWorkOrderService.saveProWorkOrder(dto);
        return Result.success(vo);
    }

    @PutMapping("/{id}")
    public Result<ProWorkOrderVO> update(@PathVariable Long id, @Validated @RequestBody ProWorkOrderDTO dto) {
        ProWorkOrderVO vo = proWorkOrderService.updateProWorkOrder(id, dto);
        return Result.success(vo);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        proWorkOrderService.deleteProWorkOrder(id);
        return Result.success();
    }

    // ========== 执行人指派 ==========

    /**
     * GET /admin/pro-work-order/users/active
     * 获取可用于指派的活跃用户列表。
     */
    @GetMapping("/users/active")
    @RequirePermission(PermissionConstant.ADMIN_WORK_ORDER_ASSIGN)
    public Result<List<SimpleUserVO>> getActiveUsers() {
        List<SimpleUserVO> users = proWorkOrderService.getActiveUsersForAssignment();
        return Result.success(users);
    }

    /**
     * PUT /admin/pro-work-order/{id}/assign
     * 指派执行人。
     */
    @PutMapping("/{id}/assign")
    @RequirePermission(PermissionConstant.ADMIN_WORK_ORDER_ASSIGN)
    public Result<ProWorkOrderVO> assignAssignee(@PathVariable Long id, @RequestParam Long userId) {
        log.info("管理端指派执行人：workOrderId={}, userId={}", id, userId);
        ProWorkOrderVO vo = proWorkOrderService.assignAssignee(id, userId);
        return Result.success(vo);
    }

    /**
     * PUT /admin/pro-work-order/{id}/reassign
     * 更换执行人。
     */
    @PutMapping("/{id}/reassign")
    @RequirePermission(PermissionConstant.ADMIN_WORK_ORDER_ASSIGN)
    public Result<ProWorkOrderVO> reassignAssignee(@PathVariable Long id, @RequestParam Long userId) {
        log.info("管理端更换执行人：workOrderId={}, userId={}", id, userId);
        ProWorkOrderVO vo = proWorkOrderService.reassignAssignee(id, userId);
        return Result.success(vo);
    }

    /**
     * PUT /admin/pro-work-order/{id}/unassign
     * 取消指派。
     */
    @PutMapping("/{id}/unassign")
    @RequirePermission(PermissionConstant.ADMIN_WORK_ORDER_ASSIGN)
    public Result<ProWorkOrderVO> unassignAssignee(@PathVariable Long id) {
        log.info("管理端取消指派执行人：workOrderId={}", id);
        ProWorkOrderVO vo = proWorkOrderService.unassignAssignee(id);
        return Result.success(vo);
    }
}
