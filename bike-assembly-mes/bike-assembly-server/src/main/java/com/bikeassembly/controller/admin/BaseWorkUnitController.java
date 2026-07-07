package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.BaseWorkUnitDTO;
import com.bikeassembly.entity.BaseWorkUnit;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.BaseWorkUnitService;
import com.bikeassembly.vo.BaseWorkUnitVO;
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
@RequestMapping("/admin/base-work-unit")
@Slf4j
@RequiredArgsConstructor
public class BaseWorkUnitController {

    private final BaseWorkUnitService baseWorkUnitService;

    @GetMapping("/list")
    public Result<List<BaseWorkUnitVO>> list() {
        List<BaseWorkUnitVO> voList = baseWorkUnitService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<BaseWorkUnitVO> getById(@PathVariable Long id) {
        BaseWorkUnit entity = baseWorkUnitService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody BaseWorkUnitDTO dto) {
        BaseWorkUnit entity = new BaseWorkUnit();
        BeanUtils.copyProperties(dto, entity);
        baseWorkUnitService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody BaseWorkUnitDTO dto) {
        BaseWorkUnit entity = new BaseWorkUnit();
        BeanUtils.copyProperties(dto, entity);
        entity.setUnitId(id);
        baseWorkUnitService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        baseWorkUnitService.removeById(id);
        return Result.success();
    }

    private BaseWorkUnitVO toVO(BaseWorkUnit entity) {
        BaseWorkUnitVO vo = new BaseWorkUnitVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
