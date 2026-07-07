package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.BaseProcessDTO;
import com.bikeassembly.entity.BaseProcess;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.BaseProcessService;
import com.bikeassembly.vo.BaseProcessVO;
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
@RequestMapping("/admin/base-process")
@Slf4j
@RequiredArgsConstructor
public class BaseProcessController {

    private final BaseProcessService baseProcessService;

    @GetMapping("/list")
    public Result<List<BaseProcessVO>> list() {
        List<BaseProcessVO> voList = baseProcessService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<BaseProcessVO> getById(@PathVariable Long id) {
        BaseProcess entity = baseProcessService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody BaseProcessDTO dto) {
        BaseProcess entity = new BaseProcess();
        BeanUtils.copyProperties(dto, entity);
        baseProcessService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody BaseProcessDTO dto) {
        BaseProcess entity = new BaseProcess();
        BeanUtils.copyProperties(dto, entity);
        entity.setProcessId(id);
        baseProcessService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        baseProcessService.removeById(id);
        return Result.success();
    }

    private BaseProcessVO toVO(BaseProcess entity) {
        BaseProcessVO vo = new BaseProcessVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
