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
    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;
}
