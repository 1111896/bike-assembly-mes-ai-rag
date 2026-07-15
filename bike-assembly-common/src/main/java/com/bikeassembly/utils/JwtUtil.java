package com.bikeassembly.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具类，用于生成和解析 admin 端 token。
 */
@Component
public class JwtUtil {

    @Value("${bike.jwt.admin-secret-key}")
    private String adminSecretKey;

    @Value("${bike.jwt.admin-ttl}")
    private long adminTtl;

    @Value("${bike.jwt.admin-token-name}")
    private String adminTokenName;

    /**
     * 生成 JWT token，payload 中包含 userId 和 tokenType="full"。
     */
    public String createToken(Long userId) {
        SecretKey key = Keys.hmacShaKeyFor(adminSecretKey.getBytes(StandardCharsets.UTF_8));

        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claim("userId", userId)
                .claim("tokenType", "full")
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + adminTtl))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * 生成临时 token（用于微信绑定流程），5 分钟有效。
     * payload 中包含 userId 和 tokenType="temp"。
     */
    public String createTempToken(Long userId) {
        SecretKey key = Keys.hmacShaKeyFor(adminSecretKey.getBytes(StandardCharsets.UTF_8));

        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claim("userId", userId)
                .claim("tokenType", "temp")
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + 300_000L)) // 5 分钟
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * 解析 token，返回其中的 Claims。
     */
    public Claims parseToken(String token) {
        SecretKey key = Keys.hmacShaKeyFor(adminSecretKey.getBytes(StandardCharsets.UTF_8));
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    /**
     * 从 token 中提取 userId。
     */
    public Long getUserIdFromToken(String token) {
        Claims claims = parseToken(token);
        return claims.get("userId", Long.class);
    }

    /**
     * 从 token 中提取 tokenType。缺省时返回 "full"（向后兼容旧 token）。
     */
    public String getTokenType(String token) {
        Claims claims = parseToken(token);
        String type = claims.get("tokenType", String.class);
        return type != null ? type : "full";
    }

    public String getAdminTokenName() {
        return adminTokenName;
    }

    public long getAdminTtl() {
        return adminTtl;
    }
}
