package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bikeassembly.entity.SysUser;
import com.bikeassembly.mapper.SysUserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 登录失败计数服务 — 独立事务，确保登录失败计数不被外层事务回滚撤销。
 */
@Service
@Slf4j
public class LoginFailService {

    @Autowired
    private SysUserMapper sysUserMapper;

    private static final int MAX_FAIL_COUNT = 5;
    private static final int LOCK_MINUTES = 15;

    /**
     * 增加登录失败计数 — 数据库原子自增，并发安全。
     * [事务] REQUIRES_NEW 独立事务，确保失败计数不被外层回滚撤销。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void incrementFailCount(SysUser user) {
        // 原子自增：UPDATE sys_user SET login_fail_count = login_fail_count + 1 WHERE user_id = ?
        LambdaUpdateWrapper<SysUser> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SysUser::getUserId, user.getUserId())
               .setSql("login_fail_count = COALESCE(login_fail_count, 0) + 1");
        sysUserMapper.update(null, wrapper);

        // 读取最新失败次数，达到阈值则锁定
        SysUser refreshed = sysUserMapper.selectById(user.getUserId());
        if (refreshed != null && refreshed.getLoginFailCount() != null
                && refreshed.getLoginFailCount() >= MAX_FAIL_COUNT) {
            LambdaUpdateWrapper<SysUser> lockWrapper = new LambdaUpdateWrapper<>();
            lockWrapper.eq(SysUser::getUserId, user.getUserId())
                       .set(SysUser::getLockedUntil, LocalDateTime.now().plusMinutes(LOCK_MINUTES));
            sysUserMapper.update(null, lockWrapper);
            log.warn("账号锁定：userId={}, username={}, failCount={}",
                    user.getUserId(), user.getUsername(), refreshed.getLoginFailCount());
        }
    }
}
