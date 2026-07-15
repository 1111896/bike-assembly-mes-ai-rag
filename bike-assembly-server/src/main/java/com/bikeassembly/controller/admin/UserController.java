package com.bikeassembly.controller.admin;

import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.UserLoginDTO;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.RefreshTokenService;
import com.bikeassembly.service.SysMenuService;
import com.bikeassembly.service.SysUserService;
import com.bikeassembly.utils.JwtUtil;
import com.bikeassembly.vo.SysMenuVO;
import com.bikeassembly.vo.UserLoginVO;
import com.bikeassembly.vo.UserMenusVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin/user")
@Slf4j
public class UserController {

    @Autowired
    private SysUserService sysUserService;
    @Autowired
    private SysMenuService sysMenuService;

    @PostMapping("/login")
    public Result<UserLoginVO> login(@RequestBody UserLoginDTO dto) {
        log.info("用户登录：{}", dto.getUsername());
        UserLoginVO vo = sysUserService.login(dto);
        return Result.success(vo);
    }

    /**
     * 安全退出：撤销当前 Refresh Token。
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        String tokenJti = BaseContext.getCurrentTokenJti();
        sysUserService.logout(tokenJti);
        log.info("用户安全退出：tokenJti={}, userId={}", tokenJti, BaseContext.getCurrentId());
        return Result.success();
    }

    /**
     * POST /admin/user/refresh-token
     * 使用 Refresh Token 刷新 Access Token。
     * Header: token = <refresh_token>
     */
    @PostMapping("/refresh-token")
    public Result<Map<String, Object>> refreshToken(HttpServletRequest request) {
        String refreshToken = request.getHeader("token");
        if (refreshToken == null || refreshToken.isBlank()) {
            return Result.error("缺少 Refresh Token");
        }

        RefreshTokenService.RefreshResult result =
                sysUserService.refreshToken(refreshToken, JwtUtil.CLIENT_TYPE_ADMIN);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("accessToken", result.accessToken());
        data.put("refreshToken", result.refreshToken());
        data.put("tokenType", "Bearer");
        data.put("expiresIn", result.expiresIn());

        log.info("Admin Token 刷新成功");
        return Result.success(data);
    }

    @GetMapping("/menus")
    public Result<UserMenusVO> getCurrentUserMenus() {
        Long userId = BaseContext.getCurrentId();
        List<SysMenuVO> menus = sysMenuService.getCurrentUserMenuTree(userId);
        List<String> permissions = sysMenuService.getUserPermissionCodes(userId);
        UserMenusVO vo = UserMenusVO.builder()
                .menus(menus)
                .permissions(permissions)
                .build();
        return Result.success(vo);
    }
}
