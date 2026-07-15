package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

import java.io.Serializable;

@Data
@TableName("sys_user")
public class SysUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    @TableId(value = "user_id", type = IdType.AUTO)
    private Long userId;
    /** 登录账号 */
    @TableField("username")
    private String username;
    /** 密码密文 */
    @TableField("password")
    private String password;
    /** 用户姓名 */
    @TableField("nickname")
    private String nickname;
    /** 手机号 */
    @TableField("phone")
    private String phone;
    /** 角色ID */
    @TableField("role_id")
    private Long roleId;
    /** 微信openid */
    @TableField("openid")
    private String openid;
    /** 微信头像 */
    @TableField("avatar")
    private String avatar;
    /** 状态 */
    @TableField("status")
    private String status;
    /** 密码最后修改时间 */
    @TableField("password_changed_at")
    private LocalDateTime passwordChangedAt;
    /** 密码过期时间 */
    @TableField("password_expire_at")
    private LocalDateTime passwordExpireAt;
    /** 是否必须修改密码 */
    @TableField("must_change_password")
    private Integer mustChangePassword;
    /** 连续登录失败次数 */
    @TableField("login_fail_count")
    private Integer loginFailCount;
    /** 账号锁定截止时间 */
    @TableField("locked_until")
    private LocalDateTime lockedUntil;
    /** 最后登录时间 */
    @TableField("last_login_time")
    private LocalDateTime lastLoginTime;
    /** 最后登录IP */
    @TableField("last_login_ip")
    private String lastLoginIp;
    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;
    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;
}
