package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.EqmMaintenanceDTO;
import com.bikeassembly.entity.EqmMaintenance;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.EqmMaintenanceService;
import com.bikeassembly.vo.EqmMaintenanceVO;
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
@RequestMapping("/admin/eqm-maintenance")
@Slf4j
@RequiredArgsConstructor
public class EqmMaintenanceController {

    private final EqmMaintenanceService eqmMaintenanceService;

    @GetMapping("/list")
    public Result<List<EqmMaintenanceVO>> list() {
        List<EqmMaintenanceVO> voList = eqmMaintenanceService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<EqmMaintenanceVO> getById(@PathVariable Long id) {
        EqmMaintenance entity = eqmMaintenanceService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody EqmMaintenanceDTO dto) {
        EqmMaintenance entity = new EqmMaintenance();
        BeanUtils.copyProperties(dto, entity);
        eqmMaintenanceService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody EqmMaintenanceDTO dto) {
        EqmMaintenance entity = new EqmMaintenance();
        BeanUtils.copyProperties(dto, entity);
        entity.setMaintenanceId(id);
        eqmMaintenanceService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        eqmMaintenanceService.removeById(id);
        return Result.success();
    }

    private EqmMaintenanceVO toVO(EqmMaintenance entity) {
        EqmMaintenanceVO vo = new EqmMaintenanceVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
