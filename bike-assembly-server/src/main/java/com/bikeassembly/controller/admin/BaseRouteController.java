package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.BaseRouteDTO;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.BaseRouteService;
import com.bikeassembly.validation.OnCreate;
import com.bikeassembly.vo.BaseRouteVO;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/admin/base-route")
@Slf4j
public class BaseRouteController {

    @Autowired
    private BaseRouteService baseRouteService;

    @GetMapping("/list")
    public Result<List<BaseRouteVO>> list() {
        List<BaseRouteVO> voList = baseRouteService.listRoutes();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<BaseRouteVO> getById(@PathVariable Long id) {
        BaseRouteVO vo = baseRouteService.getRouteById(id);
        return Result.success(vo);
    }

    @PostMapping
    public Result<BaseRouteVO> save(@Validated({Default.class, OnCreate.class}) @RequestBody BaseRouteDTO dto) {
        BaseRouteVO vo = baseRouteService.saveRoute(dto);
        return Result.success(vo);
    }

    @PutMapping("/{id}")
    public Result<BaseRouteVO> update(@PathVariable Long id, @Validated @RequestBody BaseRouteDTO dto) {
        BaseRouteVO vo = baseRouteService.updateRoute(id, dto);
        return Result.success(vo);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        baseRouteService.deleteRoute(id);
        return Result.success();
    }
}
