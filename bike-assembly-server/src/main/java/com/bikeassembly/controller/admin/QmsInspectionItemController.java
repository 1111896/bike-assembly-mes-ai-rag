package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.QmsInspectionItemDTO;
import com.bikeassembly.entity.QmsInspectionItem;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.QmsInspectionItemService;
import com.bikeassembly.vo.QmsInspectionItemVO;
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
@RequestMapping("/admin/qms-inspection-item")
@Slf4j
@RequiredArgsConstructor
public class QmsInspectionItemController {

    private final QmsInspectionItemService qmsInspectionItemService;

    @GetMapping("/list")
    public Result<List<QmsInspectionItemVO>> list() {
        List<QmsInspectionItemVO> voList = qmsInspectionItemService.list().stream().map(this::toVO).toList();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<QmsInspectionItemVO> getById(@PathVariable Long id) {
        QmsInspectionItem entity = qmsInspectionItemService.getById(id);
        if (entity == null) {
            return Result.error("数据不存在");
        }
        return Result.success(toVO(entity));
    }

    @PostMapping
    public Result<Void> save(@RequestBody QmsInspectionItemDTO dto) {
        QmsInspectionItem entity = new QmsInspectionItem();
        BeanUtils.copyProperties(dto, entity);
        qmsInspectionItemService.save(entity);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody QmsInspectionItemDTO dto) {
        QmsInspectionItem entity = new QmsInspectionItem();
        BeanUtils.copyProperties(dto, entity);
        entity.setInspectionItemId(id);
        qmsInspectionItemService.updateById(entity);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        qmsInspectionItemService.removeById(id);
        return Result.success();
    }

    private QmsInspectionItemVO toVO(QmsInspectionItem entity) {
        QmsInspectionItemVO vo = new QmsInspectionItemVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
