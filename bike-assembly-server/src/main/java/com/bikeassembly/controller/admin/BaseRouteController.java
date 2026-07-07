package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.BaseRouteDTO;
import com.bikeassembly.entity.BaseRoute;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.BaseRouteService;
import com.bikeassembly.vo.BaseRouteVO;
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
@RequestMapping("/admin/base-route")
@Slf4j
@RequiredArgsConstructor
public class BaseRouteController {

    private final BaseRouteService baseRouteService;

    @GetMapping("/list")
    public Result<List<BaseRouteVO>> list() {
        List<BaseRouteVO> voList = baseRouteService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<BaseRouteVO> getById(@PathVariable Long id) {
        BaseRoute entity = baseRouteService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody BaseRouteDTO dto) {
        BaseRoute entity = new BaseRoute();
        BeanUtils.copyProperties(dto, entity);
        baseRouteService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody BaseRouteDTO dto) {
        BaseRoute entity = new BaseRoute();
        BeanUtils.copyProperties(dto, entity);
        entity.setRouteId(id);
        baseRouteService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        baseRouteService.removeById(id);
        return Result.success();
    }

    private BaseRouteVO toVO(BaseRoute entity) {
        BaseRouteVO vo = new BaseRouteVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
