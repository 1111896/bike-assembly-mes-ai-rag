-- ============================================================
-- Migration: Refresh Token 双 Token 认证机制
-- 创建 user_refresh_token 表，用于持久化 Refresh Token。
-- 可重复执行（幂等）。
-- ============================================================

CREATE TABLE IF NOT EXISTS `user_refresh_token` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`         BIGINT       NOT NULL COMMENT '用户ID',
    `client_type`     VARCHAR(16)  NOT NULL COMMENT '客户端类型: admin / app',
    `token_jti`       VARCHAR(64)  NOT NULL COMMENT 'JWT JTI 唯一标识',
    `token_hash`      VARCHAR(128) NOT NULL COMMENT 'Refresh Token SHA-256 哈希',
    `expires_at`      DATETIME     NOT NULL COMMENT '过期时间',
    `revoked`         TINYINT      NOT NULL DEFAULT 0 COMMENT '是否已撤销: 0=有效 1=已撤销',
    `revoked_at`      DATETIME     NULL     COMMENT '撤销时间',
    `replaced_by_jti` VARCHAR(64)  NULL     COMMENT '替换此token的新token JTI（Token Rotation）',
    `device_info`     VARCHAR(256) NULL     COMMENT '设备信息',
    `ip_address`      VARCHAR(64)  NULL     COMMENT 'IP地址',
    `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_token_jti` (`token_jti`),
    INDEX `idx_ut_user_client` (`user_id`, `client_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Refresh Token 持久化表';
