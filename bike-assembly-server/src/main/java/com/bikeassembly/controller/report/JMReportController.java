package com.bikeassembly.controller.report;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.result.Result;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 积木报表（JimuReport）集成控制器 — V3.3。
 * 提供报表设计器和预览入口，通过 iframe 嵌入管理端。
 *
 * <h3>集成方式</h3>
 * <p>JimuReport 作为独立服务部署（或通过 JAR 内嵌），本控制器提供：
 * <ul>
 *   <li>报表入口 URL（含临时 Token，用于 iframe 免登）</li>
 *   <li>与项目 RBAC 权限体系集成</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/admin/report/jimu")
public class JMReportController {

    @Value("${bike.report.jimu-url:}")
    private String jimuUrl;

    @Value("${bike.report.jimu-secret:bikeAssemblyMesJimuReportSecret2024}")
    private String jimuSecret;

    private static final long REPORT_TOKEN_TTL = 30 * 60 * 1000; // 30 分钟

    /**
     * GET /admin/report/jimu/designer-url
     * 获取报表设计器 URL（含临时 Token）。
     * 权限：admin:report:design
     */
    @GetMapping("/designer-url")
    @RequirePermission("admin:report:design")
    public Result<Map<String, Object>> getDesignerUrl(HttpServletRequest request) {
        String token = generateReportToken();
        String baseUrl = resolveBaseUrl(request);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("url", baseUrl + "/jmreport-designer/list?token=" + token);
        data.put("token", token);
        data.put("expiresIn", REPORT_TOKEN_TTL / 1000);
        return Result.success(data);
    }

    /**
     * GET /admin/report/jimu/view-url
     * 获取报表预览 URL（含临时 Token）。
     * 权限：admin:report:view
     */
    @GetMapping("/view-url")
    @RequirePermission("admin:report:view")
    public Result<Map<String, Object>> getViewUrl(HttpServletRequest request) {
        String token = generateReportToken();
        String baseUrl = resolveBaseUrl(request);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("url", baseUrl + "/jmreport/list?token=" + token);
        data.put("token", token);
        data.put("expiresIn", REPORT_TOKEN_TTL / 1000);
        return Result.success(data);
    }

    /**
     * GET /admin/report/jimu/url
     * 获取积木报表基础 URL（向后兼容旧接口）。
     */
    @GetMapping("/url")
    public Result<String> getJMReportUrl(HttpServletRequest request) {
        String baseUrl = resolveBaseUrl(request);
        return Result.success(baseUrl + "/jmreport/list");
    }

    private String resolveBaseUrl(HttpServletRequest request) {
        if (jimuUrl != null && !jimuUrl.isBlank()) {
            return jimuUrl;
        }
        String scheme = request.getScheme();
        String serverName = request.getServerName();
        int serverPort = request.getServerPort();
        return scheme + "://" + serverName + ":" + serverPort;
    }

    /**
     * 生成临时报表访问 Token（HMAC-SHA256）。
     * 此 Token 仅用于 JimuReport 内嵌免登，不可用于业务 API。
     */
    private String generateReportToken() {
        SecretKey key = Keys.hmacShaKeyFor(jimuSecret.getBytes(StandardCharsets.UTF_8));
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .setId(UUID.randomUUID().toString())
                .claim("purpose", "jimu-report")
                .claim("tokenType", "report-temp")
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + REPORT_TOKEN_TTL))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
