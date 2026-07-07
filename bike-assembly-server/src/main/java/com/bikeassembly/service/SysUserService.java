package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.UserLoginDTO;
import com.bikeassembly.entity.SysUser;
import com.bikeassembly.vo.UserLoginVO;

public interface SysUserService extends IService<SysUser> {

    /**
     * 用户登录。
     */
    UserLoginVO login(UserLoginDTO dto);
}
