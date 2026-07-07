package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.QmsDefectDTO;
import com.bikeassembly.entity.QmsDefect;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.QmsDefectService;
import com.bikeassembly.vo.QmsDefectVO;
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
@RequestMapping("/admin/qms-defect")
@Slf4j
@RequiredArgsConstructor
public class QmsDefectController {

    private final QmsDefectService qmsDefectService;

    @GetMapping("/list")
    public Result<List<QmsDefectVO>> list() {
        List<QmsDefectVO> voList = qmsDefectService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<QmsDefectVO> getById(@PathVariable Long id) {
        QmsDefect entity = qmsDefectService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody QmsDefectDTO dto) {
        QmsDefect entity = new QmsDefect();
        BeanUtils.copyProperties(dto, entity);
        qmsDefectService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody QmsDefectDTO dto) {
        QmsDefect entity = new QmsDefect();
        BeanUtils.copyProperties(dto, entity);
        entity.setDefectId(id);
        qmsDefectService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        qmsDefectService.removeById(id);
        return Result.success();
    }

    private QmsDefectVO toVO(QmsDefect entity) {
        QmsDefectVO vo = new QmsDefectVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
