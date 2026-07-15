package com.bikeassembly.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserLoginVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String username;

    private String nickname;

    private Long roleId;

    /** @deprecated 请使用 accessToken */
    private String token;

    /** Access Token (短有效期) */
    private String accessToken;

    /** Refresh Token (长有效期) */
    private String refreshToken;

    /** Token 类型，固定为 "Bearer" */
    private String tokenType;

    /** Access Token 有效期（秒） */
    private Long expiresIn;

    /** 是否必须修改密码（首次登录/重置后） */
    private Integer mustChangePassword;

    private List<String> permissions;

    private String dataScope;
}
