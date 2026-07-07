package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.BaseEquipmentDTO;
import com.bikeassembly.entity.BaseEquipment;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.BaseEquipmentService;
import com.bikeassembly.vo.BaseEquipmentVO;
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
@RequestMapping("/admin/base-equipment")
@Slf4j
@RequiredArgsConstructor
public class BaseEquipmentController {

    private final BaseEquipmentService baseEquipmentService;

    @GetMapping("/list")
    public Result<List<BaseEquipmentVO>> list() {
        List<BaseEquipmentVO> voList = baseEquipmentService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<BaseEquipmentVO> getById(@PathVariable Long id) {
        BaseEquipment entity = baseEquipmentService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody BaseEquipmentDTO dto) {
        BaseEquipment entity = new BaseEquipment();
        BeanUtils.copyProperties(dto, entity);
        baseEquipmentService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody BaseEquipmentDTO dto) {
        BaseEquipment entity = new BaseEquipment();
        BeanUtils.copyProperties(dto, entity);
        entity.setEquipmentId(id);
        baseEquipmentService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        baseEquipmentService.removeById(id);
        return Result.success();
    }

    private BaseEquipmentVO toVO(BaseEquipment entity) {
        BaseEquipmentVO vo = new BaseEquipmentVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
