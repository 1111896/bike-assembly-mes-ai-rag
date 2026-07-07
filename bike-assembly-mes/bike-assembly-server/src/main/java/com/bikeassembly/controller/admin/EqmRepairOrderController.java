package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.EqmRepairOrderDTO;
import com.bikeassembly.entity.EqmRepairOrder;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.EqmRepairOrderService;
import com.bikeassembly.vo.EqmRepairOrderVO;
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
@RequestMapping("/admin/eqm-repair-order")
@Slf4j
@RequiredArgsConstructor
public class EqmRepairOrderController {

    private final EqmRepairOrderService eqmRepairOrderService;

    @GetMapping("/list")
    public Result<List<EqmRepairOrderVO>> list() {
        List<EqmRepairOrderVO> voList = eqmRepairOrderService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<EqmRepairOrderVO> getById(@PathVariable Long id) {
        EqmRepairOrder entity = eqmRepairOrderService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody EqmRepairOrderDTO dto) {
        EqmRepairOrder entity = new EqmRepairOrder();
        BeanUtils.copyProperties(dto, entity);
        eqmRepairOrderService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody EqmRepairOrderDTO dto) {
        EqmRepairOrder entity = new EqmRepairOrder();
        BeanUtils.copyProperties(dto, entity);
        entity.setRepairId(id);
        eqmRepairOrderService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        eqmRepairOrderService.removeById(id);
        return Result.success();
    }

    private EqmRepairOrderVO toVO(EqmRepairOrder entity) {
        EqmRepairOrderVO vo = new EqmRepairOrderVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
