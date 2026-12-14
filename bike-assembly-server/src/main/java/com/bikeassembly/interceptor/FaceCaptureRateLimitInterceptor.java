package com.bikeassembly.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import java.util.HashMap;
import java.util.Map;

/** Bounded per-instance IP buckets; untrusted forwarded headers cannot bypass the limit. */
@Component
public class FaceCaptureRateLimitInterceptor implements HandlerInterceptor {
    private final Map<String, Bucket> buckets = new HashMap<>();
    private record Bucket(long second, int count) { }

    @Override
    public synchronized boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        long second = System.currentTimeMillis() / 1000;
        String key = request.getRemoteAddr() + (request.getRequestURI().endsWith("face-detection") ? ":preview" : ":login");
        if (buckets.size() >= 4096) buckets.entrySet().removeIf(entry -> entry.getValue().second < second - 60);
        Bucket old = buckets.get(key);
        int count = old == null || old.second != second ? 0 : old.count;
        int limit = request.getRequestURI().endsWith("face-detection") ? 10 : 5;
        if (count >= limit || old == null && buckets.size() >= 4096) {
            response.setStatus(429);
            response.setContentType("application/json;charset=UTF-8");
            response.setHeader("Retry-After", "1");
            response.getWriter().write("{\"code\":0,\"msg\":\"操作频繁，请稍后重试\"}");
            return false;
        }
        buckets.put(key, new Bucket(second, count + 1));
        return true;
    }
}
