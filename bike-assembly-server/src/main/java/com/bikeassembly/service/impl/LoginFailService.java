package com.bikeassembly.service.impl;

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
     * [答辩重点] 增加登录失败计数。
     * [事务] REQUIRES_NEW 独立事务 —— 这是关键设计点：
     *   密码错误时外层 login() 方法会抛异常回滚，如果失败计数在同一事务中，也会被回滚，
     *   导致攻击者可以无限尝试密码而不会被锁定。独立事务确保失败计数一定被持久化。
     * [业务规则] 失败次数达到 MAX_FAIL_COUNT（5次）时，设置 lockedUntil = now + LOCK_MINUTES（15分钟）
     * [数据库操作] 更新 sys_user 表的 login_fail_count 和 locked_until 字段
     * [状态变化] loginFailCount += 1，如果 >= 5 则 lockedUntil = now + 15分钟
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void incrementFailCount(SysUser user) {
        int failCount = (user.getLoginFailCount() != null ? user.getLoginFailCount() : 0) + 1;
        SysUser failUpdate = new SysUser();
        failUpdate.setUserId(user.getUserId());
        failUpdate.setLoginFailCount(failCount);
        if (failCount >= MAX_FAIL_COUNT) {
            failUpdate.setLockedUntil(LocalDateTime.now().plusMinutes(LOCK_MINUTES));
            log.warn("账号锁定：userId={}, username={}, failCount={}", user.getUserId(), user.getUsername(), failCount);
        }
        sysUserMapper.updateById(failUpdate);
    }
}
