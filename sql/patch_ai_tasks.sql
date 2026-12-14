-- Run after patch_ai_workbench.sql and patch_ai_workbench_v2.sql. Additive and repeatable.
CREATE TABLE IF NOT EXISTS ai_workspace (
  workspace_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  owner_id BIGINT NOT NULL,
  name VARCHAR(80) NOT NULL,
  context TEXT NOT NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  KEY idx_workspace_owner (owner_id, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ai_task (
  task_id VARCHAR(36) NOT NULL PRIMARY KEY,
  owner_id BIGINT NOT NULL,
  workspace_id BIGINT NULL,
  conversation_id BIGINT NOT NULL,
  title VARCHAR(120) NOT NULL,
  question TEXT NOT NULL,
  context_snapshot TEXT NOT NULL,
  retrieval_mode VARCHAR(16) NOT NULL,
  provider VARCHAR(16) NOT NULL,
  task_type VARCHAR(16) NOT NULL,
  status VARCHAR(24) NOT NULL,
  request_key VARCHAR(128) NOT NULL,
  request_hash VARCHAR(64) NOT NULL,
  parent_task_id VARCHAR(36) NULL,
  data_scope VARCHAR(16) NOT NULL,
  scope_fingerprint VARCHAR(64) NOT NULL,
  steps_json MEDIUMTEXT NULL,
  content MEDIUMTEXT NULL,
  result_json MEDIUMTEXT NULL,
  plan_id VARCHAR(36) NULL,
  error_message VARCHAR(300) NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  started_at DATETIME NULL,
  finished_at DATETIME NULL,
  UNIQUE KEY uk_task_submission (owner_id, request_key),
  KEY idx_task_owner_updated (owner_id, updated_at),
  KEY idx_task_queue (status, created_at),
  KEY idx_task_workspace (workspace_id, owner_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ai_task_action (
  action_id VARCHAR(36) NOT NULL PRIMARY KEY,
  task_id VARCHAR(36) NOT NULL,
  owner_id BIGINT NOT NULL,
  operation VARCHAR(32) NOT NULL,
  work_order_id BIGINT NULL,
  target VARCHAR(180) NOT NULL,
  impact VARCHAR(500) NOT NULL,
  reason TEXT NOT NULL,
  expected_version INT NULL,
  expected_status VARCHAR(24) NULL,
  status VARCHAR(24) NOT NULL,
  result_json MEDIUMTEXT NULL,
  created_at DATETIME NOT NULL,
  confirmed_at DATETIME NULL,
  KEY idx_task_action_owner (task_id, owner_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
