package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.WmsLocationDTO;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.WmsLocationService;
import com.bikeassembly.vo.WmsLocationVO;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/wms-location")
@Slf4j
public class WmsLocationController {

    @Autowired
    private WmsLocationService wmsLocationService;

    @GetMapping("/list")
    public Result<PageResult<WmsLocationVO>> list(@RequestParam(defaultValue = "1") Long page,
                                                    @RequestParam(defaultValue = "15") Long size) {
        PageResult<WmsLocationVO> pageResult = wmsLocationService.listWmsLocations(page, size);
        return Result.success(pageResult);
    }

    @GetMapping("/{id}")
    public Result<WmsLocationVO> getById(@PathVariable Long id) {
        WmsLocationVO vo = wmsLocationService.getWmsLocationById(id);
        return Result.success(vo);
    }

    @PostMapping
    public Result<WmsLocationVO> save(@Validated({Default.class, OnCreate.class}) @RequestBody WmsLocationDTO dto) {
        WmsLocationVO vo = wmsLocationService.saveWmsLocation(dto);
        return Result.success(vo);
    }

    @PutMapping("/{id}")
    public Result<WmsLocationVO> update(@PathVariable Long id, @Validated @RequestBody WmsLocationDTO dto) {
        WmsLocationVO vo = wmsLocationService.updateWmsLocation(id, dto);
        return Result.success(vo);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        wmsLocationService.deleteWmsLocation(id);
        return Result.success();
    }
}
