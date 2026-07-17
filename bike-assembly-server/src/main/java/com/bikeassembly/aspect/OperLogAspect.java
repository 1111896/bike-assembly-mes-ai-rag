package com.bikeassembly.aspect;

import com.bikeassembly.annotation.OperLog;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.entity.SysOperLog;
import com.bikeassembly.entity.SysUser;
import com.bikeassembly.mapper.SysOperLogMapper;
import com.bikeassembly.mapper.SysUserMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * [答辩入口] 操作日志 AOP 切面。
 * [核心业务] 拦截 @OperLog 注解的方法，自动记录操作日志到 sys_oper_log 表。
 *   成功时 status="0"，异常时 status="1" 并记录错误信息（截断至 250 字符）
 * [数据库操作] finally 块中写入 sys_oper_log，确保无论成功失败都记录
 * [权限控制] 操作人信息从 BaseContext.getCurrentId() 获取，无需登录时标记为 "SYSTEM"
 */
@Aspect
@Component
@Slf4j
@RequiredArgsConstructor
public class OperLogAspect {

    private final SysOperLogMapper sysOperLogMapper;
    private final SysUserMapper sysUserMapper;
    private final HttpServletRequest request;

    @Around("@annotation(operLog)")
    public Object around(ProceedingJoinPoint joinPoint, OperLog operLog) throws Throwable {
        SysOperLog logEntry = new SysOperLog();
        logEntry.setModule(operLog.module());
        logEntry.setOperType(operLog.operType());
        logEntry.setOperTime(LocalDateTime.now());

        // 操作人信息
        Long userId = BaseContext.getCurrentId();
        if (userId != null) {
            logEntry.setOperUserId(userId);
            SysUser user = sysUserMapper.selectById(userId);
            if (user != null) {
                String displayName = user.getNickname() != null && !user.getNickname().isBlank()
                        ? user.getNickname() : user.getUsername();
                logEntry.setOperUser(displayName);
            }
        } else {
            logEntry.setOperUser("SYSTEM");
        }

        // 请求信息
        try {
            logEntry.setOperIp(getClientIp(request));
            logEntry.setRequestMethod(request.getMethod());
        } catch (Exception ignored) {
            // request 不可用时跳过
        }

        try {
            Object result = joinPoint.proceed();
            logEntry.setStatus("0");
            return result;
        } catch (Throwable e) {
            logEntry.setStatus("1");
            String errMsg = e.getMessage();
            if (errMsg != null && errMsg.length() > 250) {
                errMsg = errMsg.substring(0, 250) + "...";
            }
            logEntry.setErrorMsg(errMsg);
            throw e;
        } finally {
            try {
                sysOperLogMapper.insert(logEntry);
            } catch (Exception e) {
                log.error("操作日志写入失败", e);
            }
        }
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
