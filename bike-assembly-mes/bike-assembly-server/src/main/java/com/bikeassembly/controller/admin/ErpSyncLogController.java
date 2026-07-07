package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.ErpSyncLogDTO;
import com.bikeassembly.entity.ErpSyncLog;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.ErpSyncLogService;
import com.bikeassembly.vo.ErpSyncLogVO;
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
@RequestMapping("/admin/erp-sync-log")
@Slf4j
@RequiredArgsConstructor
public class ErpSyncLogController {

    private final ErpSyncLogService erpSyncLogService;

    @GetMapping("/list")
    public Result<List<ErpSyncLogVO>> list() {
        List<ErpSyncLogVO> voList = erpSyncLogService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<ErpSyncLogVO> getById(@PathVariable Long id) {
        ErpSyncLog entity = erpSyncLogService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody ErpSyncLogDTO dto) {
        ErpSyncLog entity = new ErpSyncLog();
        BeanUtils.copyProperties(dto, entity);
        erpSyncLogService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody ErpSyncLogDTO dto) {
        ErpSyncLog entity = new ErpSyncLog();
        BeanUtils.copyProperties(dto, entity);
        entity.setSyncId(id);
        erpSyncLogService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        erpSyncLogService.removeById(id);
        return Result.success();
    }

    private ErpSyncLogVO toVO(ErpSyncLog entity) {
        ErpSyncLogVO vo = new ErpSyncLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
