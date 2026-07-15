package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.LocalDateTime;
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
import com.bikeassembly.entity.SysUserPasswordHistory;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.SysRoleMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.mapper.SysUserMapper;
import com.bikeassembly.service.PermissionService;
import com.bikeassembly.service.RefreshTokenService;
import com.bikeassembly.service.SysUserService;
import com.bikeassembly.service.WechatService;
import com.bikeassembly.utils.JwtUtil;
import com.bikeassembly.vo.SysUserVO;
import com.bikeassembly.vo.UserLoginVO;
import com.bikeassembly.vo.WxBindVO;
import com.bikeassembly.vo.WxLoginVO;
import com.bikeassembly.utils.PasswordValidator;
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
    @Autowired
    private RefreshTokenService refreshTokenService;
    @Autowired
    private com.bikeassembly.mapper.SysUserPasswordHistoryMapper passwordHistoryMapper;

    // ========== 登录逻辑 ==========

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();
    private static final int MAX_FAIL_COUNT = 5;
    private static final int LOCK_MINUTES = 15;
    private static final int PASSWORD_HISTORY_COUNT = 5;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserLoginVO login(UserLoginDTO dto) {
        // 1. 根据用户名查询用户
        SysUser user = sysUserMapper.getByUsername(dto.getUsername());
        if (user == null) {
            throw new BaseException(MessageConstant.ACCOUNT_NOT_FOUND);
        }

        // 2. 检查账号是否被锁定
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now())) {
            throw new BaseException("账号已被锁定，请" + LOCK_MINUTES + "分钟后再试");
        }

        // 3. 密码校验
        if (!ENCODER.matches(dto.getPassword(), user.getPassword())) {
            // 登录失败：增加失败计数
            int failCount = (user.getLoginFailCount() != null ? user.getLoginFailCount() : 0) + 1;
            SysUser failUpdate = new SysUser();
            failUpdate.setUserId(user.getUserId());
            failUpdate.setLoginFailCount(failCount);
            if (failCount >= MAX_FAIL_COUNT) {
                failUpdate.setLockedUntil(LocalDateTime.now().plusMinutes(LOCK_MINUTES));
                log.warn("账号锁定：userId={}, username={}, failCount={}", user.getUserId(), user.getUsername(), failCount);
            }
            sysUserMapper.updateById(failUpdate);
            throw new BaseException(MessageConstant.PASSWORD_ERROR);
        }

        // 4. 账号状态检查
        if ("1".equals(user.getStatus())) {
            throw new BaseException(MessageConstant.ACCOUNT_DISABLED);
        }

        // 5. 登录成功：重置失败计数 + 更新登录信息
        SysUser successUpdate = new SysUser();
        successUpdate.setUserId(user.getUserId());
        successUpdate.setLoginFailCount(0);
        successUpdate.setLockedUntil(null);
        successUpdate.setLastLoginTime(LocalDateTime.now());
        sysUserMapper.updateById(successUpdate);

        // 4. 生成双 Token
        String accessToken = jwtUtil.createAdminAccessToken(user.getUserId(), user.getUsername());
        String refreshToken = jwtUtil.createAdminRefreshToken(user.getUserId(), user.getUsername());

        // 5. 持久化 Refresh Token
        refreshTokenService.saveRefreshToken(user.getUserId(), JwtUtil.CLIENT_TYPE_ADMIN,
                jwtUtil.getTokenJti(refreshToken), refreshToken,
                jwtUtil.getAdminTtl() * 336, null, null); // 7 days

        // 6. 返回 UserLoginVO（含权限码和数据范围）
        List<String> permissions = new ArrayList<>(permissionService.getUserPermissions(user.getUserId()));
        String dataScope = permissionService.getUserDataScope(user.getUserId());

        return UserLoginVO.builder()
                .id(user.getUserId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .roleId(user.getRoleId())
                .token(accessToken)
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(jwtUtil.getAdminTtl() / 1000)
                .mustChangePassword(user.getMustChangePassword())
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
        String rawPassword = entity.getPassword();
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new BaseException("密码不能为空");
        }
        // 密码复杂度校验
        PasswordValidator.Result vr = PasswordValidator.validate(rawPassword, entity.getUsername(), 8, 64);
        if (!vr.valid) throw new BaseException(vr.message);

        entity.setPassword(ENCODER.encode(rawPassword));
        entity.setPasswordChangedAt(LocalDateTime.now());
        entity.setMustChangePassword(1);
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

    // ==================== 密码安全 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) throw new BaseException(MessageConstant.DATA_NOT_FOUND);

        // 验证旧密码
        if (oldPassword == null || !ENCODER.matches(oldPassword, user.getPassword())) {
            throw new BaseException("旧密码错误");
        }

        // 新密码复杂度校验
        PasswordValidator.Result vr = PasswordValidator.validate(newPassword, user.getUsername(), 8, 64);
        if (!vr.valid) throw new BaseException(vr.message);

        // 新旧密码不能相同
        if (ENCODER.matches(newPassword, user.getPassword())) {
            throw new BaseException("新密码不能与当前密码相同");
        }

        // 历史密码检查
        java.util.List<String> historyHashes = getRecentPasswordHashes(userId);
        for (String hash : historyHashes) {
            if (ENCODER.matches(newPassword, hash)) {
                throw new BaseException("该密码近期已经使用过");
            }
        }

        // 保存旧密码到历史
        savePasswordToHistory(userId, user.getPassword());

        // 更新密码
        SysUser update = new SysUser();
        update.setUserId(userId);
        update.setPassword(ENCODER.encode(newPassword));
        update.setPasswordChangedAt(LocalDateTime.now());
        update.setMustChangePassword(0);
        sysUserMapper.updateById(update);

        // 撤销所有 Refresh Token
        refreshTokenService.revokeAllUserTokens(userId);

        log.info("密码修改成功：userId={}", userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long userId, String newPassword) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) throw new BaseException(MessageConstant.DATA_NOT_FOUND);

        // 新密码复杂度校验
        PasswordValidator.Result vr = PasswordValidator.validate(newPassword, user.getUsername(), 8, 64);
        if (!vr.valid) throw new BaseException(vr.message);

        // 更新密码 + 强制下次登录修改
        SysUser update = new SysUser();
        update.setUserId(userId);
        update.setPassword(ENCODER.encode(newPassword));
        update.setPasswordChangedAt(LocalDateTime.now());
        update.setMustChangePassword(1); // 管理员重置后必须修改
        sysUserMapper.updateById(update);

        // 撤销所有 Refresh Token
        refreshTokenService.revokeAllUserTokens(userId);

        log.info("管理员重置密码：userId={}", userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unlockAccount(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) throw new BaseException(MessageConstant.DATA_NOT_FOUND);

        SysUser update = new SysUser();
        update.setUserId(userId);
        update.setLoginFailCount(0);
        update.setLockedUntil(null);
        sysUserMapper.updateById(update);

        log.info("管理员解锁账号：userId={}", userId);
    }

    private void savePasswordToHistory(Long userId, String passwordHash) {
        SysUserPasswordHistory history = new SysUserPasswordHistory();
        history.setUserId(userId);
        history.setPasswordHash(passwordHash);
        history.setCreateTime(LocalDateTime.now());
        passwordHistoryMapper.insert(history);

        // 只保留最近 N 次历史
        java.util.List<SysUserPasswordHistory> all = passwordHistoryMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUserPasswordHistory>()
                        .eq(SysUserPasswordHistory::getUserId, userId)
                        .orderByDesc(SysUserPasswordHistory::getCreateTime));
        if (all.size() > PASSWORD_HISTORY_COUNT) {
            for (int i = PASSWORD_HISTORY_COUNT; i < all.size(); i++) {
                passwordHistoryMapper.deleteById(all.get(i).getHistoryId());
            }
        }
    }

    private java.util.List<String> getRecentPasswordHashes(Long userId) {
        java.util.List<SysUserPasswordHistory> list = passwordHistoryMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUserPasswordHistory>()
                        .eq(SysUserPasswordHistory::getUserId, userId)
                        .orderByDesc(SysUserPasswordHistory::getCreateTime)
                        .last("LIMIT " + PASSWORD_HISTORY_COUNT));
        return list.stream().map(SysUserPasswordHistory::getPasswordHash)
                .collect(java.util.stream.Collectors.toList());
    }

    // ========== Refresh Token ==========

    @Override
    public RefreshTokenService.RefreshResult refreshToken(String rawRefreshToken, String clientType) {
        return refreshTokenService.rotateRefreshToken(rawRefreshToken, clientType);
    }

    @Override
    public void logout(String tokenJti) {
        if (tokenJti != null) {
            refreshTokenService.revokeRefreshToken(tokenJti);
            log.info("用户安全退出：tokenJti={}", tokenJti);
        }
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
