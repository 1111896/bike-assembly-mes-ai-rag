package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.ProWorkOrderDTO;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.ProWorkOrderService;
import com.bikeassembly.vo.ProWorkOrderVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/admin/pro-work-order")
@Slf4j
@RequiredArgsConstructor
public class ProWorkOrderController {

    private final ProWorkOrderService proWorkOrderService;

    @GetMapping("/list")
    public Result<List<ProWorkOrderVO>> list() {
        List<ProWorkOrderVO> voList = proWorkOrderService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<ProWorkOrderVO> getById(@PathVariable Long id) {
        ProWorkOrder entity = proWorkOrderService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody ProWorkOrderDTO dto) {
        ProWorkOrder entity = new ProWorkOrder();
        BeanUtils.copyProperties(dto, entity);
        proWorkOrderService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody ProWorkOrderDTO dto) {
        ProWorkOrder entity = new ProWorkOrder();
        BeanUtils.copyProperties(dto, entity);
        entity.setWorkOrderId(id);
        proWorkOrderService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        proWorkOrderService.removeById(id);
        return Result.success();
    }

    private ProWorkOrderVO toVO(ProWorkOrder entity) {
        ProWorkOrderVO vo = new ProWorkOrderVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
