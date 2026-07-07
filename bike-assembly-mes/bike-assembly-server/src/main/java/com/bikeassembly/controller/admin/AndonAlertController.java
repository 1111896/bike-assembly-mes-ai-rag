package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.AndonAlertDTO;
import com.bikeassembly.entity.AndonAlert;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.AndonAlertService;
import com.bikeassembly.vo.AndonAlertVO;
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
@RequestMapping("/admin/andon-alert")
@Slf4j
@RequiredArgsConstructor
public class AndonAlertController {

    private final AndonAlertService andonAlertService;

    @GetMapping("/list")
    public Result<List<AndonAlertVO>> list() {
        List<AndonAlertVO> voList = andonAlertService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<AndonAlertVO> getById(@PathVariable Long id) {
        AndonAlert entity = andonAlertService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody AndonAlertDTO dto) {
        AndonAlert entity = new AndonAlert();
        BeanUtils.copyProperties(dto, entity);
        andonAlertService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody AndonAlertDTO dto) {
        AndonAlert entity = new AndonAlert();
        BeanUtils.copyProperties(dto, entity);
        entity.setAlertId(id);
        andonAlertService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        andonAlertService.removeById(id);
        return Result.success();
    }

    private AndonAlertVO toVO(AndonAlert entity) {
        AndonAlertVO vo = new AndonAlertVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
