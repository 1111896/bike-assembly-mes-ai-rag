package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.BaseWorkUnitDTO;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.BaseWorkUnitService;
import com.bikeassembly.vo.BaseWorkUnitVO;

import com.bikeassembly.validation.OnCreate;
import jakarta.validation.groups.Default;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.beans.factory.annotation.Autowired;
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
public class BaseWorkUnitController {

    @Autowired
    private BaseWorkUnitService baseWorkUnitService;

    @GetMapping("/list")
    public Result<List<BaseWorkUnitVO>> list() {
        List<BaseWorkUnitVO> voList = baseWorkUnitService.listWorkUnits();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<BaseWorkUnitVO> getById(@PathVariable Long id) {
        BaseWorkUnitVO vo = baseWorkUnitService.getWorkUnitById(id);
        return Result.success(vo);
    }

    @PostMapping
    public Result<BaseWorkUnitVO> save(@Validated({Default.class, OnCreate.class}) @RequestBody BaseWorkUnitDTO dto) {
        BaseWorkUnitVO vo = baseWorkUnitService.saveWorkUnit(dto);
        return Result.success(vo);
    }

    @PutMapping("/{id}")
    public Result<BaseWorkUnitVO> update(@PathVariable Long id, @Validated @RequestBody BaseWorkUnitDTO dto) {
        BaseWorkUnitVO vo = baseWorkUnitService.updateWorkUnit(id, dto);
        return Result.success(vo);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        baseWorkUnitService.deleteWorkUnit(id);
        return Result.success();
    }
}
