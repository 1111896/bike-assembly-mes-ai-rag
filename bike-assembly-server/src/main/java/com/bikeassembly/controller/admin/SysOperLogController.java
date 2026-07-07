package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.SysOperLogDTO;
import com.bikeassembly.entity.SysOperLog;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.SysOperLogService;
import com.bikeassembly.vo.SysOperLogVO;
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
@RequestMapping("/admin/sys-oper-log")
@Slf4j
@RequiredArgsConstructor
public class SysOperLogController {

    private final SysOperLogService sysOperLogService;

    @GetMapping("/list")
    public Result<List<SysOperLogVO>> list() {
        List<SysOperLogVO> voList = sysOperLogService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<SysOperLogVO> getById(@PathVariable Long id) {
        SysOperLog entity = sysOperLogService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody SysOperLogDTO dto) {
        SysOperLog entity = new SysOperLog();
        BeanUtils.copyProperties(dto, entity);
        sysOperLogService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody SysOperLogDTO dto) {
        SysOperLog entity = new SysOperLog();
        BeanUtils.copyProperties(dto, entity);
        entity.setLogId(id);
        sysOperLogService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        sysOperLogService.removeById(id);
        return Result.success();
    }

    private SysOperLogVO toVO(SysOperLog entity) {
        SysOperLogVO vo = new SysOperLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
