package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.SysUserDTO;
import com.bikeassembly.dto.UserLoginDTO;
import com.bikeassembly.entity.SysUser;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.mapper.SysUserMapper;
import com.bikeassembly.service.SysUserService;
import com.bikeassembly.utils.JwtUtil;
import com.bikeassembly.vo.SysUserVO;
import com.bikeassembly.vo.UserLoginVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;


@Service
@Slf4j
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements SysUserService {

    @Autowired
    private SysUserMapper sysUserMapper;
    @Autowired
    private JwtUtil jwtUtil;

    // ========== 登录逻辑 ==========

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    @Override
    public UserLoginVO login(UserLoginDTO dto) {
        // 1. 根据用户名查询用户
        SysUser user = sysUserMapper.getByUsername(dto.getUsername());
        if (user == null) {
            throw new BaseException(MessageConstant.ACCOUNT_NOT_FOUND);
        }

        // 2. 密码校验（BCrypt 密文比较）
        if (!ENCODER.matches(dto.getPassword(), user.getPassword())) {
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

    // ========== CRUD 方法 ==========

    @Override
    public SysUserVO saveUser(SysUserDTO dto) {
        checkUsernameUnique(dto.getUsername(), null);

        SysUser entity = toEntity(dto);
        // 密码 BCrypt 加密后入库；此处加 null guard 防止 ENCODER.encode(null) 触发 NPE
        if (entity.getPassword() == null || entity.getPassword().isBlank()) {
            throw new BaseException("密码不能为空");
        }
        entity.setPassword(ENCODER.encode(entity.getPassword()));
        sysUserMapper.insert(entity);
        log.info("新增用户成功：userId={}, username={}", entity.getUserId(), entity.getUsername());

        return toVO(entity);
    }

    @Override
    public SysUserVO updateUser(Long id, SysUserDTO dto) {
        SysUser existing = sysUserMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        checkUsernameUnique(dto.getUsername(), id);

        SysUser entity = toEntity(dto);
        entity.setUserId(id);
        // 密码处理：前端可能不传密码（只改昵称/角色），此时保留原密码
        if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
            entity.setPassword(ENCODER.encode(dto.getPassword()));
        } else {
            entity.setPassword(existing.getPassword());
        }
        sysUserMapper.updateById(entity);
        log.info("修改用户成功：userId={}", id);

        SysUser updated = sysUserMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public SysUserVO getUserById(Long id) {
        SysUser entity = sysUserMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public PageResult<SysUserVO> listUsers(Long page, Long size, String username, String nickname) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(username != null && !username.isBlank(), SysUser::getUsername, username)
               .like(nickname != null && !nickname.isBlank(), SysUser::getNickname, nickname);
        Page<SysUser> pageParam = new Page<>(page, size);
        IPage<SysUser> pageResult = sysUserMapper.selectPage(pageParam, wrapper);
        List<SysUserVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteUser(Long id) {
        SysUser existing = sysUserMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        sysUserMapper.deleteById(id);
        log.info("删除用户成功：userId={}", id);
    }

    // ========== 私有方法 ==========

    private void checkUsernameUnique(String username, Long excludeId) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUser::getUsername, username);
        if (excludeId != null) {
            wrapper.ne(SysUser::getUserId, excludeId);
        }
        if (sysUserMapper.selectCount(wrapper) > 0) {
            throw new BaseException("用户名已存在：" + username);
        }
    }

    private SysUser toEntity(SysUserDTO dto) {
        SysUser entity = new SysUser();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private SysUserVO toVO(SysUser entity) {
        SysUserVO vo = new SysUserVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
