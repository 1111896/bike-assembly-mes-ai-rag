package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.dto.SysUserDTO;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.SysUserService;
import com.bikeassembly.validation.OnCreate;
import com.bikeassembly.vo.SysUserVO;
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
@RequestMapping("/admin/sys-user")
@Slf4j
public class SysUserController {

    @Autowired
    private SysUserService sysUserService;

    @GetMapping("/list")
    @RequirePermission("admin:user:view")
    public Result<PageResult<SysUserVO>> list(@RequestParam(defaultValue = "1") Long page,
                                                @RequestParam(defaultValue = "15") Long size,
                                                @RequestParam(required = false) String username,
                                                @RequestParam(required = false) String nickname) {
        PageResult<SysUserVO> pageResult = sysUserService.listUsers(page, size, username, nickname);
        return Result.success(pageResult);
    }

    @GetMapping("/{id}")
    @RequirePermission("admin:user:view")
    public Result<SysUserVO> getById(@PathVariable Long id) {
        SysUserVO vo = sysUserService.getUserById(id);
        return Result.success(vo);
    }

    @PostMapping
    @RequirePermission("admin:user:manage")
    public Result<SysUserVO> save(@Validated({Default.class, OnCreate.class}) @RequestBody SysUserDTO dto) {
        SysUserVO vo = sysUserService.saveUser(dto);
        return Result.success(vo);
    }

    @PutMapping("/{id}")
    @RequirePermission("admin:user:manage")
    public Result<SysUserVO> update(@PathVariable Long id, @Validated @RequestBody SysUserDTO dto) {
        SysUserVO vo = sysUserService.updateUser(id, dto);
        return Result.success(vo);
    }

    @DeleteMapping("/{id}")
    @RequirePermission("admin:user:manage")
    public Result<Void> delete(@PathVariable Long id) {
        sysUserService.deleteUser(id);
        return Result.success();
    }
}
