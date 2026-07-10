package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.ProWorkProcessDTO;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.ProWorkProcessService;
import com.bikeassembly.validation.OnCreate;
import com.bikeassembly.vo.ProWorkProcessVO;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/admin/pro-work-process")
@Slf4j
public class ProWorkProcessController {

    @Autowired
    private ProWorkProcessService proWorkProcessService;

    @GetMapping("/list")
    public Result<List<ProWorkProcessVO>> list() {
        List<ProWorkProcessVO> voList = proWorkProcessService.listProWorkProcesses();
        return Result.success(voList);
    }

    @GetMapping("/{id}")
    public Result<ProWorkProcessVO> getById(@PathVariable Long id) {
        ProWorkProcessVO vo = proWorkProcessService.getProWorkProcessById(id);
        return Result.success(vo);
    }

    @PostMapping
    public Result<ProWorkProcessVO> save(@Validated({Default.class, OnCreate.class}) @RequestBody ProWorkProcessDTO dto) {
        ProWorkProcessVO vo = proWorkProcessService.saveProWorkProcess(dto);
        return Result.success(vo);
    }

    @PutMapping("/{id}")
    public Result<ProWorkProcessVO> update(@PathVariable Long id, @Validated @RequestBody ProWorkProcessDTO dto) {
        ProWorkProcessVO vo = proWorkProcessService.updateProWorkProcess(id, dto);
        return Result.success(vo);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        proWorkProcessService.deleteProWorkProcess(id);
        return Result.success();
    }
}
