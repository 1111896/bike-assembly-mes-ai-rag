package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.RoleOption;
import com.bikeassembly.dto.SysUserDTO;
import com.bikeassembly.dto.UserLoginDTO;
import com.bikeassembly.dto.WxBindDTO;
import com.bikeassembly.dto.WxLoginDTO;
import com.bikeassembly.entity.SysRole;
import com.bikeassembly.entity.SysUser;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.SysRoleMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.mapper.SysUserMapper;
import com.bikeassembly.service.PermissionService;
import com.bikeassembly.service.SysUserService;
import com.bikeassembly.service.WechatService;
import com.bikeassembly.utils.JwtUtil;
import com.bikeassembly.vo.SysUserVO;
import com.bikeassembly.vo.UserLoginVO;
import com.bikeassembly.vo.WxBindVO;
import com.bikeassembly.vo.WxLoginVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@Slf4j
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements SysUserService {

    @Autowired
    private SysUserMapper sysUserMapper;
    @Autowired
    private SysRoleMapper sysRoleMapper;
    @Autowired
    private JwtUtil jwtUtil;
    @Autowired
    private WechatService wechatService;
    @Autowired
    private PermissionService permissionService;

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

        // 5. 返回 UserLoginVO（含权限码和数据范围）
        List<String> permissions = new ArrayList<>(permissionService.getUserPermissions(user.getUserId()));
        String dataScope = permissionService.getUserDataScope(user.getUserId());

        return UserLoginVO.builder()
                .id(user.getUserId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .roleId(user.getRoleId())
                .token(token)
                .permissions(permissions)
                .dataScope(dataScope)
                .build();
    }

    // ========== 微信登录逻辑 ==========

    /** 微信小程序默认角色编码 */
    private static final String DEFAULT_APP_ROLE_KEY = "operator";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WxLoginVO wxLogin(WxLoginDTO dto) {
        // 1. 调用微信 code2Session 换取 openid
        String openid = wechatService.code2Session(dto.getCode());

        // 2. 查询该 openid 是否已绑定用户
        SysUser user = sysUserMapper.findByOpenid(openid);

        // 3. 获取可用角色列表
        List<RoleOption> availableRoles = getAvailableRoles();

        if (user != null) {
            // 账号状态检查
            if ("1".equals(user.getStatus())) {
                throw new BaseException(MessageConstant.ACCOUNT_DISABLED);
            }

            // 已有用户无角色：自动分配默认小程序角色
            if (user.getRoleId() == null) {
                SysRole defaultRole = getDefaultAppRole();
                if (defaultRole != null) {
                    user.setRoleId(defaultRole.getRoleId());
                    sysUserMapper.updateById(user);
                    log.info("微信用户 {} 自动分配默认角色：roleId={}, roleKey={}",
                            user.getUserId(), defaultRole.getRoleId(), defaultRole.getRoleKey());
                }
            }

            // 完整登录
            String token = jwtUtil.createToken(user.getUserId());
            return WxLoginVO.builder()
                    .status(1)
                    .userId(user.getUserId())
                    .username(user.getUsername())
                    .nickname(user.getNickname())
                    .roleId(user.getRoleId())
                    .token(token)
                    .availableRoles(availableRoles)
                    .build();
        }

        // 4. 新用户：自动创建记录并分配默认小程序角色
        SysRole defaultRole = getDefaultAppRole();
        SysUser newUser = new SysUser();
        newUser.setUsername("wx_" + openid.substring(0, Math.min(openid.length(), 12)));
        newUser.setOpenid(openid);
        newUser.setNickname(dto.getNickname() != null ? dto.getNickname() : "微信用户");
        newUser.setAvatar(dto.getAvatar());
        // 随机密码，该账号无法通过用户名密码登录（除非后续绑定）
        newUser.setPassword(ENCODER.encode(UUID.randomUUID().toString()));
        newUser.setRoleId(defaultRole != null ? defaultRole.getRoleId() : null);
        newUser.setStatus("0");

        sysUserMapper.insert(newUser);
        log.info("微信新用户自动创建成功：userId={}, openid={}***, roleId={}",
                newUser.getUserId(), openid.substring(0, 6), newUser.getRoleId());

        // 新用户也直接完整登录
        String token = jwtUtil.createToken(newUser.getUserId());
        return WxLoginVO.builder()
                .status(1)
                .userId(newUser.getUserId())
                .username(newUser.getUsername())
                .nickname(newUser.getNickname())
                .roleId(newUser.getRoleId())
                .token(token)
                .availableRoles(availableRoles)
                .build();
    }

    /**
     * 获取微信小程序默认角色（按 role_key 查询，不硬编码 ID）。
     */
    private SysRole getDefaultAppRole() {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysRole::getRoleKey, DEFAULT_APP_ROLE_KEY)
               .eq(SysRole::getStatus, "0");
        return sysRoleMapper.selectOne(wrapper);
    }

    @Override
    public WxBindVO bindUser(Long userId, WxBindDTO dto) {
        SysUser currentUser = sysUserMapper.selectById(userId);
        if (currentUser == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        if ("existing".equals(dto.getBindType())) {
            // ========== 绑定已有账号 ==========
            if (dto.getUsername() == null || dto.getUsername().isBlank()
                    || dto.getPassword() == null || dto.getPassword().isBlank()) {
                throw new BaseException("请输入用户名和密码");
            }

            // 验证目标账号
            SysUser targetUser = sysUserMapper.getByUsername(dto.getUsername());
            if (targetUser == null) {
                throw new BaseException("账号不存在");
            }
            if ("1".equals(targetUser.getStatus())) {
                throw new BaseException(MessageConstant.ACCOUNT_DISABLED);
            }
            if (!ENCODER.matches(dto.getPassword(), targetUser.getPassword())) {
                throw new BaseException(MessageConstant.PASSWORD_ERROR);
            }

            // 将微信信息绑定到已有账号
            targetUser.setOpenid(currentUser.getOpenid());
            if (currentUser.getAvatar() != null && !currentUser.getAvatar().isBlank()) {
                targetUser.setAvatar(currentUser.getAvatar());
            }
            if (currentUser.getNickname() != null && !currentUser.getNickname().isBlank()
                    && !currentUser.getNickname().startsWith("微信用户")) {
                targetUser.setNickname(currentUser.getNickname());
            }
            sysUserMapper.updateById(targetUser);

            // 删除自动创建的临时用户
            sysUserMapper.deleteById(userId);
            log.info("微信用户绑定已有账号成功：targetUserId={}, openid={}***, 已删除临时用户 userId={}",
                    targetUser.getUserId(),
                    currentUser.getOpenid().substring(0, 6),
                    userId);

            // 生成正式 token 返回
            String token = jwtUtil.createToken(targetUser.getUserId());
            return WxBindVO.builder()
                    .userId(targetUser.getUserId())
                    .username(targetUser.getUsername())
                    .nickname(targetUser.getNickname())
                    .roleId(targetUser.getRoleId())
                    .token(token)
                    .build();
        } else {
            // ========== 注册新账号 ==========
            if (dto.getNickname() == null || dto.getNickname().isBlank()) {
                throw new BaseException("请输入昵称");
            }
            if (dto.getRoleId() == null) {
                throw new BaseException("请选择角色");
            }

            currentUser.setNickname(dto.getNickname());
            currentUser.setRoleId(dto.getRoleId());
            sysUserMapper.updateById(currentUser);
            log.info("微信用户注册成功：userId={}, nickname={}, roleId={}",
                    userId, dto.getNickname(), dto.getRoleId());

            // 生成正式 token 返回
            String token = jwtUtil.createToken(userId);
            return WxBindVO.builder()
                    .userId(userId)
                    .username(currentUser.getUsername())
                    .nickname(dto.getNickname())
                    .roleId(dto.getRoleId())
                    .token(token)
                    .build();
        }
    }

    // ========== 私有辅助方法 ==========

    /**
     * 获取当前所有活跃角色列表。
     */
    private List<RoleOption> getAvailableRoles() {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysRole::getStatus, "0");
        List<SysRole> roles = sysRoleMapper.selectList(wrapper);
        if (roles.isEmpty()) {
            return new ArrayList<>();
        }
        return roles.stream()
                .map(r -> new RoleOption(r.getRoleId(), r.getRoleName()))
                .collect(Collectors.toList());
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

        // 角色变更时清除用户权限缓存
        if (dto.getRoleId() != null && !dto.getRoleId().equals(existing.getRoleId())) {
            permissionService.evictUserCache(id);
        }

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
