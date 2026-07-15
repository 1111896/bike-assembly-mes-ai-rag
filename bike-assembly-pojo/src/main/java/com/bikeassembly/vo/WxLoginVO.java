package com.bikeassembly.vo;

import com.bikeassembly.dto.RoleOption;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 微信登录响应 VO。
 *
 * status 含义：
 *   1 — 完整登录成功（返回 full token + 用户信息）
 *   2 — 用户已存在但无角色（返回 temp token，前端需引导选角色）
 *   3 — 新用户（返回 temp token，前端需引导绑定或注册）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WxLoginVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 登录状态：1=成功 2=需选角色 3=需绑定 */
    private Integer status;

    // ========== status=1 字段 ==========

    private Long userId;
    private String username;
    private String nickname;
    private Long roleId;
    private String token;

    // ========== status=2,3 字段 ==========

    /** 临时 token（用于后续绑定接口鉴权，5 分钟有效） */
    private String tempToken;

    /** 可用角色列表（供前端角色选择器使用） */
    private List<RoleOption> availableRoles;
}
