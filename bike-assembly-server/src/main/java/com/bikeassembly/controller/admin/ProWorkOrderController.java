package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.ProWorkOrderDTO;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.ProWorkOrderService;
import com.bikeassembly.validation.OnCreate;
import com.bikeassembly.vo.ProWorkOrderVO;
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
        PageResult<ProWorkOrderVO> pageResult = proWorkOrderService.listProWorkOrders(page, size, orderNo, productName);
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
}
