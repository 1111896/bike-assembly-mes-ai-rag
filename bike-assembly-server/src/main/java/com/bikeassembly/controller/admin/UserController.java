package com.bikeassembly.controller.admin;

import com.bikeassembly.dto.UserLoginDTO;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.SysUserService;
import com.bikeassembly.vo.UserLoginVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户登录/退出控制器，与 SysUserController（CRUD）分开。
 */
@RestController
@RequestMapping("/admin/user")
@Slf4j
public class UserController {

    @Autowired
    private SysUserService sysUserService;

    /**
     * 用户登录。
     */
    @PostMapping("/login")
    public Result<UserLoginVO> login(@RequestBody UserLoginDTO dto) {
        log.info("用户登录：{}", dto.getUsername());
        UserLoginVO vo = sysUserService.login(dto);
        return Result.success(vo);
    }

    /**
     * 用户退出。
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        log.info("用户退出");
        return Result.success();
    }
}
