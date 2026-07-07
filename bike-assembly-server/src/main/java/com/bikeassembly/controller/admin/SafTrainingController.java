package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.SafTrainingDTO;
import com.bikeassembly.entity.SafTraining;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.SafTrainingService;
import com.bikeassembly.vo.SafTrainingVO;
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
@RequestMapping("/admin/saf-training")
@Slf4j
@RequiredArgsConstructor
public class SafTrainingController {

    private final SafTrainingService safTrainingService;

    @GetMapping("/list")
    public Result<List<SafTrainingVO>> list() {
        List<SafTrainingVO> voList = safTrainingService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<SafTrainingVO> getById(@PathVariable Long id) {
        SafTraining entity = safTrainingService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody SafTrainingDTO dto) {
        SafTraining entity = new SafTraining();
        BeanUtils.copyProperties(dto, entity);
        safTrainingService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody SafTrainingDTO dto) {
        SafTraining entity = new SafTraining();
        BeanUtils.copyProperties(dto, entity);
        entity.setTrainingId(id);
        safTrainingService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        safTrainingService.removeById(id);
        return Result.success();
    }

    private SafTrainingVO toVO(SafTraining entity) {
        SafTrainingVO vo = new SafTrainingVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
