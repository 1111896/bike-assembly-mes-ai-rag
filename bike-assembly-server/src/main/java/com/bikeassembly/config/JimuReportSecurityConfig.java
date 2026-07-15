package com.bikeassembly.config;

import com.bikeassembly.utils.JwtUtil;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;

import java.io.IOException;

/**
 * JimuReport 安全桥接 — JWT 鉴权保护 /jmreport/** 路径。
 * 当 JimuReport 作为独立模块或内嵌 JAR 运行时，此过滤器确保只有已认证用户可访问。
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class JimuReportSecurityConfig {

    private final JwtUtil jwtUtil;

    @Bean
    public FilterRegistrationBean<Filter> jimuReportJwtFilter() {
        FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new JimuReportAuthFilter());
        registration.addUrlPatterns("/jmreport/*", "/jmreport-designer/*");
        registration.setOrder(-100); // 高优先级
        registration.setName("jimuReportJwtFilter");
        return registration;
    }

    private class JimuReportAuthFilter implements Filter {
        @Override
        public void doFilter(ServletRequest request, ServletResponse response,
                             FilterChain chain) throws IOException, ServletException {
            HttpServletRequest req = (HttpServletRequest) request;
            HttpServletResponse res = (HttpServletResponse) response;

            // OPTIONS 预检放行
            if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
                chain.doFilter(request, response);
                return;
            }

            String token = req.getHeader("token");
            if (token == null || token.isBlank()) {
                writeUnauthorized(res, "未登录");
                return;
            }

            try {
                var claims = jwtUtil.parseTokenWithAdminKey(token);
                String tokenType = claims.get("tokenType", String.class);
                if (!JwtUtil.TOKEN_TYPE_ACCESS.equals(tokenType)
                        && !JwtUtil.TOKEN_TYPE_FULL.equals(tokenType)) {
                    writeUnauthorized(res, "非法的Token类型");
                    return;
                }
            } catch (Exception e) {
                writeUnauthorized(res, "Token无效或已过期");
                return;
            }

            chain.doFilter(request, response);
        }

        private void writeUnauthorized(HttpServletResponse res, String msg) throws IOException {
            res.setStatus(HttpStatus.UNAUTHORIZED.value());
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"code\":401,\"msg\":\"" + msg + "\"}");
        }
    }
}
