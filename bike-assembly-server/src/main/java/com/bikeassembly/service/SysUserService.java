package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.SysUserDTO;
import com.bikeassembly.dto.UserLoginDTO;
import com.bikeassembly.entity.SysUser;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.vo.SysUserVO;
import com.bikeassembly.vo.UserLoginVO;

public interface SysUserService extends IService<SysUser> {

    /**
     * 用户登录。
     */
    UserLoginVO login(UserLoginDTO dto);

    SysUserVO saveUser(SysUserDTO dto);

    SysUserVO updateUser(Long id, SysUserDTO dto);

    SysUserVO getUserById(Long id);

    PageResult<SysUserVO> listUsers(Long page, Long size, String username, String nickname);

    void deleteUser(Long id);
}
