package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.BaseBomDTO;
import com.bikeassembly.entity.BaseBom;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.BaseBomService;
import com.bikeassembly.vo.BaseBomVO;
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
@RequestMapping("/admin/base-bom")
@Slf4j
@RequiredArgsConstructor
public class BaseBomController {

    private final BaseBomService baseBomService;

    @GetMapping("/list")
    public Result<List<BaseBomVO>> list() {
        List<BaseBomVO> voList = baseBomService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<BaseBomVO> getById(@PathVariable Long id) {
        BaseBom entity = baseBomService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody BaseBomDTO dto) {
        BaseBom entity = new BaseBom();
        BeanUtils.copyProperties(dto, entity);
        baseBomService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody BaseBomDTO dto) {
        BaseBom entity = new BaseBom();
        BeanUtils.copyProperties(dto, entity);
        entity.setBomId(id);
        baseBomService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        baseBomService.removeById(id);
        return Result.success();
    }

    private BaseBomVO toVO(BaseBom entity) {
        BaseBomVO vo = new BaseBomVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
