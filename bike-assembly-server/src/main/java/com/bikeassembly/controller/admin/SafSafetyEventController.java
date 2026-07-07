package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.SafSafetyEventDTO;
import com.bikeassembly.entity.SafSafetyEvent;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.SafSafetyEventService;
import com.bikeassembly.vo.SafSafetyEventVO;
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
@RequestMapping("/admin/saf-safety-event")
@Slf4j
@RequiredArgsConstructor
public class SafSafetyEventController {

    private final SafSafetyEventService safSafetyEventService;

    @GetMapping("/list")
    public Result<List<SafSafetyEventVO>> list() {
        List<SafSafetyEventVO> voList = safSafetyEventService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<SafSafetyEventVO> getById(@PathVariable Long id) {
        SafSafetyEvent entity = safSafetyEventService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody SafSafetyEventDTO dto) {
        SafSafetyEvent entity = new SafSafetyEvent();
        BeanUtils.copyProperties(dto, entity);
        safSafetyEventService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody SafSafetyEventDTO dto) {
        SafSafetyEvent entity = new SafSafetyEvent();
        BeanUtils.copyProperties(dto, entity);
        entity.setEventId(id);
        safSafetyEventService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        safSafetyEventService.removeById(id);
        return Result.success();
    }

    private SafSafetyEventVO toVO(SafSafetyEvent entity) {
        SafSafetyEventVO vo = new SafSafetyEventVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
