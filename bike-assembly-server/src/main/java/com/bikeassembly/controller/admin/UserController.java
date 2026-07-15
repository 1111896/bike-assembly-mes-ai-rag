package com.bikeassembly.controller.admin;

import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.UserLoginDTO;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.SysMenuService;
import com.bikeassembly.service.SysUserService;
import com.bikeassembly.vo.SysMenuVO;
import com.bikeassembly.vo.UserLoginVO;
import com.bikeassembly.vo.UserMenusVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户登录/退出/个人信息控制器，与 SysUserController（CRUD）分开。
 */
@RestController
@RequestMapping("/admin/user")
@Slf4j
public class UserController {

    @Autowired
    private SysUserService sysUserService;

    @Autowired
    private SysMenuService sysMenuService;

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

    /**
     * 获取当前登录用户的菜单树和权限码。
     * 用于管理端动态路由注册和侧边栏渲染。
     */
    @GetMapping("/menus")
    public Result<UserMenusVO> getCurrentUserMenus() {
        Long userId = BaseContext.getCurrentId();
        log.debug("查询当前用户菜单：userId={}", userId);

        List<SysMenuVO> menus = sysMenuService.getCurrentUserMenuTree(userId);
        List<String> permissions = sysMenuService.getUserPermissionCodes(userId);

        UserMenusVO vo = UserMenusVO.builder()
                .menus(menus)
                .permissions(permissions)
                .build();
        return Result.success(vo);
    }
}
