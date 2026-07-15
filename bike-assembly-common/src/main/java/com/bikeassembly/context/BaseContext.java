package com.bikeassembly.context;

import java.util.List;

/**
 * 保存当前请求上下文：用户 ID、权限列表、数据范围。
 * 由 JwtTokenInterceptor 在 preHandle 中设置，afterCompletion 中清理。
 */
public class BaseContext {

    private static final ThreadLocal<Long> threadLocal = new ThreadLocal<>();
    private static final ThreadLocal<List<String>> permissionsLocal = new ThreadLocal<>();
    private static final ThreadLocal<String> dataScopeLocal = new ThreadLocal<>();

    // ========== 用户 ID ==========

    public static void setCurrentId(Long id) {
        threadLocal.set(id);
    }

    public static Long getCurrentId() {
        return threadLocal.get();
    }

    public static void removeCurrentId() {
        threadLocal.remove();
    }

    // ========== 权限列表 ==========

    public static void setCurrentPermissions(List<String> permissions) {
        permissionsLocal.set(permissions);
    }

    public static List<String> getCurrentPermissions() {
        return permissionsLocal.get();
    }

    public static void removeCurrentPermissions() {
        permissionsLocal.remove();
    }

    // ========== 数据范围 ==========

    public static void setCurrentDataScope(String dataScope) {
        dataScopeLocal.set(dataScope);
    }

    public static String getCurrentDataScope() {
        return dataScopeLocal.get();
    }

    public static void removeCurrentDataScope() {
        dataScopeLocal.remove();
    }

    // ========== 全部清理 ==========

    public static void removeAll() {
        removeCurrentId();
        removeCurrentPermissions();
        removeCurrentDataScope();
    }
}
