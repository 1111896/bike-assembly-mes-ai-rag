package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.ProWorkProcessDTO;
import com.bikeassembly.entity.ProWorkProcess;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.ProWorkProcessService;
import com.bikeassembly.vo.ProWorkProcessVO;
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
@RequestMapping("/admin/pro-work-process")
@Slf4j
@RequiredArgsConstructor
public class ProWorkProcessController {

    private final ProWorkProcessService proWorkProcessService;

    @GetMapping("/list")
    public Result<List<ProWorkProcessVO>> list() {
        List<ProWorkProcessVO> voList = proWorkProcessService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<ProWorkProcessVO> getById(@PathVariable Long id) {
        ProWorkProcess entity = proWorkProcessService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody ProWorkProcessDTO dto) {
        ProWorkProcess entity = new ProWorkProcess();
        BeanUtils.copyProperties(dto, entity);
        proWorkProcessService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody ProWorkProcessDTO dto) {
        ProWorkProcess entity = new ProWorkProcess();
        BeanUtils.copyProperties(dto, entity);
        entity.setProcessRecordId(id);
        proWorkProcessService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        proWorkProcessService.removeById(id);
        return Result.success();
    }

    private ProWorkProcessVO toVO(ProWorkProcess entity) {
        ProWorkProcessVO vo = new ProWorkProcessVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
