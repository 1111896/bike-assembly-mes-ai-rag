package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.WmsStockDocDTO;
import com.bikeassembly.entity.WmsStockDoc;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.WmsStockDocService;
import com.bikeassembly.vo.WmsStockDocVO;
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
@RequestMapping("/admin/wms-stock-doc")
@Slf4j
@RequiredArgsConstructor
public class WmsStockDocController {

    private final WmsStockDocService wmsStockDocService;

    @GetMapping("/list")
    public Result<List<WmsStockDocVO>> list() {
        List<WmsStockDocVO> voList = wmsStockDocService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<WmsStockDocVO> getById(@PathVariable Long id) {
        WmsStockDoc entity = wmsStockDocService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody WmsStockDocDTO dto) {
        WmsStockDoc entity = new WmsStockDoc();
        BeanUtils.copyProperties(dto, entity);
        wmsStockDocService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody WmsStockDocDTO dto) {
        WmsStockDoc entity = new WmsStockDoc();
        BeanUtils.copyProperties(dto, entity);
        entity.setDocId(id);
        wmsStockDocService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        wmsStockDocService.removeById(id);
        return Result.success();
    }

    private WmsStockDocVO toVO(WmsStockDoc entity) {
        WmsStockDocVO vo = new WmsStockDocVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
