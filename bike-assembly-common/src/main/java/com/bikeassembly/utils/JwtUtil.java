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
     * 生成 JWT token，payload 中包含 userId。
     */
    public String createToken(Long userId) {
        SecretKey key = Keys.hmacShaKeyFor(adminSecretKey.getBytes(StandardCharsets.UTF_8));

        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claim("userId", userId)
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + adminTtl))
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

    public String getAdminTokenName() {
        return adminTokenName;
    }

    public long getAdminTtl() {
        return adminTtl;
    }
}
