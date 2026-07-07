package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.BaseItemDTO;
import com.bikeassembly.entity.BaseItem;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.BaseItemService;
import com.bikeassembly.vo.BaseItemVO;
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
@RequestMapping("/admin/base-item")
@Slf4j
@RequiredArgsConstructor
public class BaseItemController {

    private final BaseItemService baseItemService;

    @GetMapping("/list")
    public Result<List<BaseItemVO>> list() {
        List<BaseItemVO> voList = baseItemService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<BaseItemVO> getById(@PathVariable Long id) {
        BaseItem entity = baseItemService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody BaseItemDTO dto) {
        BaseItem entity = new BaseItem();
        BeanUtils.copyProperties(dto, entity);
        baseItemService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody BaseItemDTO dto) {
        BaseItem entity = new BaseItem();
        BeanUtils.copyProperties(dto, entity);
        entity.setItemId(id);
        baseItemService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        baseItemService.removeById(id);
        return Result.success();
    }

    private BaseItemVO toVO(BaseItem entity) {
        BaseItemVO vo = new BaseItemVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
