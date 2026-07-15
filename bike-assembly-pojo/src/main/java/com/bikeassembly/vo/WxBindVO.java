package com.bikeassembly.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 微信绑定响应 VO — 绑定/注册成功后返回。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WxBindVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    private String username;
    private String nickname;
    private Long roleId;
    private String token;
}
