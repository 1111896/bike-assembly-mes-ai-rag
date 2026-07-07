package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.WmsLocationDTO;
import com.bikeassembly.entity.WmsLocation;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.WmsLocationService;
import com.bikeassembly.vo.WmsLocationVO;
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
@RequestMapping("/admin/wms-location")
@Slf4j
@RequiredArgsConstructor
public class WmsLocationController {

    private final WmsLocationService wmsLocationService;

    @GetMapping("/list")
    public Result<List<WmsLocationVO>> list() {
        List<WmsLocationVO> voList = wmsLocationService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<WmsLocationVO> getById(@PathVariable Long id) {
        WmsLocation entity = wmsLocationService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody WmsLocationDTO dto) {
        WmsLocation entity = new WmsLocation();
        BeanUtils.copyProperties(dto, entity);
        wmsLocationService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody WmsLocationDTO dto) {
        WmsLocation entity = new WmsLocation();
        BeanUtils.copyProperties(dto, entity);
        entity.setLocationId(id);
        wmsLocationService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        wmsLocationService.removeById(id);
        return Result.success();
    }

    private WmsLocationVO toVO(WmsLocation entity) {
        WmsLocationVO vo = new WmsLocationVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
