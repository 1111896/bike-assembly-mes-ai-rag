package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.UserLoginDTO;
import com.bikeassembly.entity.SysUser;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.SysUserMapper;
import com.bikeassembly.service.SysUserService;
import com.bikeassembly.utils.JwtUtil;
import com.bikeassembly.vo.UserLoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements SysUserService {

    private final SysUserMapper sysUserMapper;
    private final JwtUtil jwtUtil;

    @Override
    public UserLoginVO login(UserLoginDTO dto) {
        // 1. 根据用户名查询用户
        SysUser user = sysUserMapper.getByUsername(dto.getUsername());
        if (user == null) {
            throw new BaseException(MessageConstant.ACCOUNT_NOT_FOUND);
        }

        // 2. 密码校验（当前明文比较）
        if (!dto.getPassword().equals(user.getPassword())) {
            throw new BaseException(MessageConstant.PASSWORD_ERROR);
        }

        // 3. 账号状态检查（status = "1" 表示停用）
        if ("1".equals(user.getStatus())) {
            throw new BaseException(MessageConstant.ACCOUNT_DISABLED);
        }

        // 4. 生成 JWT token
        String token = jwtUtil.createToken(user.getUserId());

        // 5. 返回 UserLoginVO
        return UserLoginVO.builder()
                .id(user.getUserId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .roleId(user.getRoleId())
                .token(token)
                .build();
    }
}
