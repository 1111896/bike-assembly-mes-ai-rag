package com.bikeassembly.aspect;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.exception.ForbiddenException;
import com.bikeassembly.exception.UnauthorizedException;
import com.bikeassembly.service.PermissionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * 权限校验切面。
 * 拦截 @RequirePermission 注解，检查当前用户是否拥有指定权限。
 */
@Aspect
@Component
@Slf4j
@RequiredArgsConstructor
public class PermissionAspect {

    private final PermissionService permissionService;

    @Around("@annotation(requirePermission)")
    public Object checkPermission(ProceedingJoinPoint joinPoint, RequirePermission requirePermission) throws Throwable {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new UnauthorizedException("请先登录");
        }

        String requiredPerm = requirePermission.value();
        if (!permissionService.hasPermission(userId, requiredPerm)) {
            log.warn("权限不足：userId={}, required={}", userId, requiredPerm);
            throw new ForbiddenException(MessageConstant.PERMISSION_DENIED);
        }

        return joinPoint.proceed();
    }
}
