CREATE TABLE IF NOT EXISTS `sys_outbox_event` (
  `event_id` VARCHAR(36) NOT NULL,
  `event_type` VARCHAR(96) NOT NULL,
  `routing_key` VARCHAR(128) NOT NULL,
  `payload` JSON NOT NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  `attempts` INT NOT NULL DEFAULT 0,
  `next_retry_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `published_at` DATETIME NULL,
  `last_error` VARCHAR(1000) NULL,
  PRIMARY KEY (`event_id`),
  KEY `idx_outbox_due` (`status`, `next_retry_at`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Transactional message outbox';
