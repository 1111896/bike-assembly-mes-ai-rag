package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.WmsInventoryDTO;
import com.bikeassembly.entity.WmsInventory;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.WmsInventoryService;
import com.bikeassembly.vo.WmsInventoryVO;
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
@RequestMapping("/admin/wms-inventory")
@Slf4j
@RequiredArgsConstructor
public class WmsInventoryController {

    private final WmsInventoryService wmsInventoryService;

    @GetMapping("/list")
    public Result<List<WmsInventoryVO>> list() {
        List<WmsInventoryVO> voList = wmsInventoryService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<WmsInventoryVO> getById(@PathVariable Long id) {
        WmsInventory entity = wmsInventoryService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody WmsInventoryDTO dto) {
        WmsInventory entity = new WmsInventory();
        BeanUtils.copyProperties(dto, entity);
        wmsInventoryService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody WmsInventoryDTO dto) {
        WmsInventory entity = new WmsInventory();
        BeanUtils.copyProperties(dto, entity);
        entity.setInventoryId(id);
        wmsInventoryService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        wmsInventoryService.removeById(id);
        return Result.success();
    }

    private WmsInventoryVO toVO(WmsInventory entity) {
        WmsInventoryVO vo = new WmsInventoryVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
