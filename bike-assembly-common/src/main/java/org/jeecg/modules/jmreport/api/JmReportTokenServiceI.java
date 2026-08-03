package org.jeecg.modules.jmreport.api;

/**
 * JimuReport（积木报表）Token 认证 SPI 接口。
 *
 * <p>接入方需要实现此接口并注册为 Spring Bean，
 * JimuReport 将通过该接口获取当前用户信息并进行权限校验。</p>
 *
 * @author bicycle
 * @date 2025/1/10 00:10
 */
public interface JmReportTokenServiceI {

    /**
     * 通过 token 获取当前用户名。
     *
     * @param token 请求中的 token
     * @return 用户名
     */
    String getUsername(String token);

    /**
     * 通过 token 获取当前用户角色列表。
     *
     * @param token 请求中的 token
     * @return 角色编码数组
     */
    String[] getRoles(String token);

    /**
     * 校验 token 是否有效。
     *
     * @param token 请求中的 token
     * @return true=有效，false=无效
     */
    Boolean verifyToken(String token);
}
