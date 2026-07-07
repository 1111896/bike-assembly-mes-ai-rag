package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.QmsInspectionDTO;
import com.bikeassembly.entity.QmsInspection;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.QmsInspectionService;
import com.bikeassembly.vo.QmsInspectionVO;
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
@RequestMapping("/admin/qms-inspection")
@Slf4j
@RequiredArgsConstructor
public class QmsInspectionController {

    private final QmsInspectionService qmsInspectionService;

    @GetMapping("/list")
    public Result<List<QmsInspectionVO>> list() {
        List<QmsInspectionVO> voList = qmsInspectionService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<QmsInspectionVO> getById(@PathVariable Long id) {
        QmsInspection entity = qmsInspectionService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody QmsInspectionDTO dto) {
        QmsInspection entity = new QmsInspection();
        BeanUtils.copyProperties(dto, entity);
        qmsInspectionService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody QmsInspectionDTO dto) {
        QmsInspection entity = new QmsInspection();
        BeanUtils.copyProperties(dto, entity);
        entity.setInspectionId(id);
        qmsInspectionService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        qmsInspectionService.removeById(id);
        return Result.success();
    }

    private QmsInspectionVO toVO(QmsInspection entity) {
        QmsInspectionVO vo = new QmsInspectionVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
