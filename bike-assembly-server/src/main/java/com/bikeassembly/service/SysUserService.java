package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.SysUserDTO;
import com.bikeassembly.dto.UserLoginDTO;
import com.bikeassembly.entity.SysUser;
import com.bikeassembly.vo.SysUserVO;
import com.bikeassembly.vo.UserLoginVO;

import java.util.List;

public interface SysUserService extends IService<SysUser> {

    /**
     * 用户登录。
     */
    UserLoginVO login(UserLoginDTO dto);

    SysUserVO saveUser(SysUserDTO dto);

    SysUserVO updateUser(Long id, SysUserDTO dto);

    SysUserVO getUserById(Long id);

    List<SysUserVO> listUsers(String username, String nickname);

    void deleteUser(Long id);
}
