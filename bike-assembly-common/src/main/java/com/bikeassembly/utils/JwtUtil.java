package com.bikeassembly.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.SignatureException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 工具类 — V3.3 支持双通道 (admin/app) + 双 Token 类型 (access/refresh)。
 */
@Component
public class JwtUtil {

    // ==================== Admin 配置 ====================
    @Value("${bike.jwt.admin.secret-key}")
    private String adminSecretKey;
    @Value("${bike.jwt.admin.access-token-ttl}")
    private long adminAccessTtl;
    @Value("${bike.jwt.admin.refresh-token-ttl}")
    private long adminRefreshTtl;
    @Value("${bike.jwt.admin.token-name}")
    private String adminTokenName;

    // ==================== App 配置 ====================
    @Value("${bike.jwt.app.secret-key}")
    private String appSecretKey;
    @Value("${bike.jwt.app.access-token-ttl}")
    private long appAccessTtl;
    @Value("${bike.jwt.app.refresh-token-ttl}")
    private long appRefreshTtl;
    @Value("${bike.jwt.app.token-name}")
    private String appTokenName;

    // ==================== Token 类型常量 ====================
    public static final String TOKEN_TYPE_ACCESS = "access";
    public static final String TOKEN_TYPE_REFRESH = "refresh";
    public static final String TOKEN_TYPE_TEMP = "temp";
    public static final String TOKEN_TYPE_FULL = "full"; // 向后兼容

    public static final String CLIENT_TYPE_ADMIN = "admin";
    public static final String CLIENT_TYPE_APP = "app";

    // ==================== 公共 API ====================

    /** 生成管理端 Access Token */
    public String createAdminAccessToken(Long userId, String username) {
        return createToken(userId, username, CLIENT_TYPE_ADMIN, TOKEN_TYPE_ACCESS,
                adminSecretKey, adminAccessTtl);
    }

    /** 生成管理端 Refresh Token */
    public String createAdminRefreshToken(Long userId, String username) {
        return createToken(userId, username, CLIENT_TYPE_ADMIN, TOKEN_TYPE_REFRESH,
                adminSecretKey, adminRefreshTtl);
    }

    /** 生成小程序 Access Token */
    public String createAppAccessToken(Long userId, String username) {
        return createToken(userId, username, CLIENT_TYPE_APP, TOKEN_TYPE_ACCESS,
                appSecretKey, appAccessTtl);
    }

    /** 生成小程序 Refresh Token */
    public String createAppRefreshToken(Long userId, String username) {
        return createToken(userId, username, CLIENT_TYPE_APP, TOKEN_TYPE_REFRESH,
                appSecretKey, appRefreshTtl);
    }

    /** 生成临时 Token（微信绑定流程，5分钟有效） */
    public String createTempToken(Long userId) {
        return createToken(userId, null, CLIENT_TYPE_APP, TOKEN_TYPE_TEMP,
                appSecretKey, 300_000L);
    }

    // ---- 向后兼容方法（旧代码依赖）----

    /** @deprecated 使用 createAdminAccessToken 替代 */
    public String createToken(Long userId) {
        return createAdminAccessToken(userId, null);
    }

    // ==================== Token 解析 ====================

    /** 使用 admin 密钥解析 token */
    public Claims parseTokenWithAdminKey(String token) {
        return parseToken(token, adminSecretKey);
    }

    /** 使用 app 密钥解析 token */
    public Claims parseTokenWithAppKey(String token) {
        return parseToken(token, appSecretKey);
    }

    /** 尝试两种密钥解析 token */
    public Claims parseTokenAny(String token) {
        try {
            return parseTokenWithAdminKey(token);
        } catch (SignatureException | MalformedJwtException e) {
            return parseTokenWithAppKey(token);
        }
    }

    /** @deprecated 使用 parseTokenWithAdminKey 或 parseTokenAny 替代 */
    public Claims parseToken(String token) {
        return parseTokenWithAdminKey(token);
    }

    // ==================== Claims 提取 ====================

    public Long getUserIdFromToken(String token) {
        Claims claims = parseTokenAny(token);
        return claims.get("userId", Long.class);
    }

    public String getTokenType(String token) {
        Claims claims = parseTokenAny(token);
        String type = claims.get("tokenType", String.class);
        return type != null ? type : TOKEN_TYPE_FULL;
    }

    public String getClientType(String token) {
        Claims claims = parseTokenAny(token);
        return claims.get("clientType", String.class);
    }

    public String getUsername(String token) {
        Claims claims = parseTokenAny(token);
        return claims.get("username", String.class);
    }

    public String getTokenJti(String token) {
        Claims claims = parseTokenAny(token);
        return claims.getId();
    }

    // ---- 向后兼容 ----
    public String getAdminTokenName() { return adminTokenName; }
    public long getAdminTtl() { return adminAccessTtl; }

    // ==================== 内部实现 ====================

    private String createToken(Long userId, String username, String clientType,
                                String tokenType, String secretKey, long ttl) {
        SecretKey key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
        long now = System.currentTimeMillis();

        var builder = Jwts.builder()
                .setId(UUID.randomUUID().toString())
                .claim("userId", userId)
                .claim("tokenType", tokenType)
                .claim("clientType", clientType)
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + ttl));

        if (username != null) {
            builder.claim("username", username);
        }

        return builder.signWith(key, SignatureAlgorithm.HS256).compact();
    }

    private Claims parseToken(String token, String secretKey) {
        SecretKey key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
