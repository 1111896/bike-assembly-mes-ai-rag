package com.bikeassembly.interceptor;

import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.utils.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.SignatureException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JWT 拦截器：校验 admin 端请求的 token，并将 userId 放入 BaseContext。
 * 注意：拦截器 preHandle 中的异常不会被 @RestControllerAdvice 捕获，
 * 因此这里直接写 JSON 响应。
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class JwtTokenAdminInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {

        // 放行 OPTIONS 请求（CORS 预检）
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        // 从请求头获取 token
        String tokenName = jwtUtil.getAdminTokenName();
        String token = request.getHeader(tokenName);

        if (token == null || token.isBlank()) {
            log.warn("请求缺少 token，URI={}", request.getRequestURI());
            writeErrorResponse(response, HttpStatus.UNAUTHORIZED, MessageConstant.TOKEN_INVALID);
            return false;
        }

        // 解析 JWT
        try {
            Claims claims = jwtUtil.parseToken(token);
            Long userId = claims.get("userId", Long.class);
            BaseContext.setCurrentId(userId);
            log.debug("JWT 校验通过，userId={}, URI={}", userId, request.getRequestURI());
            return true;
        } catch (ExpiredJwtException e) {
            log.warn("token 已过期，URI={}", request.getRequestURI());
            writeErrorResponse(response, HttpStatus.UNAUTHORIZED, "token已过期，请重新登录");
            return false;
        } catch (SignatureException | MalformedJwtException e) {
            log.warn("token 无效，URI={}", request.getRequestURI());
            writeErrorResponse(response, HttpStatus.UNAUTHORIZED, MessageConstant.TOKEN_INVALID);
            return false;
        } catch (Exception e) {
            log.error("JWT 解析异常，URI={}", request.getRequestURI(), e);
            writeErrorResponse(response, HttpStatus.UNAUTHORIZED, MessageConstant.TOKEN_INVALID);
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex)
            throws Exception {
        // 清理 ThreadLocal，防止内存泄漏
        BaseContext.removeCurrentId();
    }

    /**
     * 写 JSON 错误响应，格式与 Result 保持一致。
     */
    private void writeErrorResponse(HttpServletResponse response, HttpStatus status, String message)
            throws Exception {
        response.setStatus(status.value());
        response.setContentType("application/json;charset=UTF-8");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", 0);
        body.put("msg", message);
        body.put("data", null);
        body.put("path", null);
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("requestId", null);

        response.getWriter().write(OBJECT_MAPPER.writeValueAsString(body));
    }
}
