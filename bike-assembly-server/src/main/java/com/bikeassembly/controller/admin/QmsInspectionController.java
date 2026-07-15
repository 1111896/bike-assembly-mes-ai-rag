package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.QmsInspectionDTO;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.QmsInspectionService;
import com.bikeassembly.validation.OnCreate;
import com.bikeassembly.vo.QmsInspectionVO;
import jakarta.validation.groups.Default;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/qms-inspection")
@Slf4j
public class QmsInspectionController {

    @Autowired
    private QmsInspectionService qmsInspectionService;

    @GetMapping("/list")
    public Result<PageResult<QmsInspectionVO>> list(@RequestParam(defaultValue = "1") Long page,
                                                     @RequestParam(defaultValue = "15") Long size,
                                                     @RequestParam(required = false) String inspectionNo,
                                                     @RequestParam(required = false) String itemName,
                                                     @RequestParam(required = false) String inspector) {
        PageResult<QmsInspectionVO> pageResult = qmsInspectionService.listQmsInspections(page, size, inspectionNo, itemName, inspector, null);
        return Result.success(pageResult);
    }

    @GetMapping("/{id}")
    public Result<QmsInspectionVO> getById(@PathVariable Long id) {
        QmsInspectionVO vo = qmsInspectionService.getQmsInspectionById(id);
        return Result.success(vo);
    }

    @PostMapping
    public Result<QmsInspectionVO> save(@Validated({Default.class, OnCreate.class}) @RequestBody QmsInspectionDTO dto) {
        QmsInspectionVO vo = qmsInspectionService.saveQmsInspection(dto);
        return Result.success(vo);
    }

    @PutMapping("/{id}")
    public Result<QmsInspectionVO> update(@PathVariable Long id, @Validated @RequestBody QmsInspectionDTO dto) {
        QmsInspectionVO vo = qmsInspectionService.updateQmsInspection(id, dto);
        return Result.success(vo);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        qmsInspectionService.deleteQmsInspection(id);
        return Result.success();
    }
}
