package com.bikeassembly.service;

import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.mapper.SysUserMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

/** Captures resolved scope and permissions, never a reusable grant of authority. */
@Service
@RequiredArgsConstructor
public class AiTaskAccessService {
    private final PermissionService permissions;
    private final DataScopeService scopes;
    private final SysUserMapper users;
    private final ObjectMapper json;

    public void refresh(Long owner) {
        permissions.evictUserCache(owner);
        check(owner);
    }

    public void check(Long owner) {
        var user = owner == null ? null : users.selectById(owner);
        if (user == null || !"0".equals(user.getStatus()) || Integer.valueOf(1).equals(user.getMustChangePassword())
                || user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now())
                || user.getPasswordExpireAt() != null && user.getPasswordExpireAt().isBefore(LocalDateTime.now())
                || !permissions.hasPermission(owner, PermissionConstant.ADMIN_AI_VIEW))
            throw new IllegalArgumentException("账号或 AI 访问权限已变化，请重新登录检查");
    }
    public String fingerprint(Long owner) {
        var scope = scopes.resolve(owner);
        return hash(serialize(List.of(scope.name(), scope.unitIds().stream().sorted().toList(),
                permissions.getUserPermissions(owner).stream().sorted().toList())));
    }
    public String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
    private String serialize(Object value) {
        try { return json.writeValueAsString(value); } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
