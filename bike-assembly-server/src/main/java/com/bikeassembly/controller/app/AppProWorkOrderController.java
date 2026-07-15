package com.bikeassembly.controller.app;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.result.Result;
import com.bikeassembly.exception.ForbiddenException;
import com.bikeassembly.service.PermissionService;
import com.bikeassembly.service.ProWorkOrderService;
import com.bikeassembly.vo.ProWorkOrderVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序端工单接口 — 只读查询，支持 scope=mine|all。
 */
@RestController
@RequestMapping("/app/pro-work-order")
@Slf4j
public class AppProWorkOrderController {

    @Autowired
    private ProWorkOrderService proWorkOrderService;
    @Autowired
    private PermissionService permissionService;

    /**
     * 获取工单列表（支持 scope=mine|all）。
     * GET /app/pro-work-order/list?scope=mine&orderNo=&productName=
     */
    @GetMapping("/list")
    @RequirePermission(PermissionConstant.APP_WORK_ORDER_VIEW)
    public Result<List<ProWorkOrderVO>> list(@RequestParam(defaultValue = "mine") String scope,
                                              @RequestParam(required = false) String orderNo,
                                              @RequestParam(required = false) String productName) {
        if ("all".equals(scope)) {
            // 检查 view-all 权限
            if (!permissionService.hasPermission(
                    com.bikeassembly.context.BaseContext.getCurrentId(),
                    PermissionConstant.APP_WORK_ORDER_VIEW_ALL)) {
                throw new ForbiddenException(MessageConstant.PERMISSION_DENIED);
            }
        }
        PageResult<ProWorkOrderVO> pageResult = proWorkOrderService.listProWorkOrders(1L, 9999L, orderNo, productName, scope);
        return Result.success(pageResult.getRecords());
    }

    /**
     * 获取单条工单详情（含归属校验）。
     * GET /app/pro-work-order/{id}
     */
    @GetMapping("/{id}")
    @RequirePermission(PermissionConstant.APP_WORK_ORDER_VIEW)
    public Result<ProWorkOrderVO> getById(@PathVariable Long id) {
        ProWorkOrderVO vo = proWorkOrderService.getProWorkOrderById(id);
        return Result.success(vo);
    }
}
