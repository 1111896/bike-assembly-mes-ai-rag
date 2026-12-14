CREATE TABLE IF NOT EXISTS ai_conversation (
  conversation_id BIGINT NOT NULL AUTO_INCREMENT,
  owner_id BIGINT NOT NULL,
  title VARCHAR(180) NOT NULL DEFAULT '新建对话',
  retrieval_mode VARCHAR(16) NOT NULL,
  workflow_version_id BIGINT NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  PRIMARY KEY (conversation_id),
  KEY idx_ai_conversation_owner_updated (owner_id, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ai_conversation_message (
  message_id BIGINT NOT NULL AUTO_INCREMENT,
  conversation_id BIGINT NOT NULL,
  owner_id BIGINT NOT NULL,
  role VARCHAR(16) NOT NULL,
  content MEDIUMTEXT NOT NULL,
  retrieval_mode VARCHAR(16) NOT NULL,
  workflow_version_id BIGINT NULL,
  status VARCHAR(24) NOT NULL,
  reply_to_message_id BIGINT NULL,
  request_key VARCHAR(128) NULL,
  request_hash VARCHAR(64) NULL,
  sources_json MEDIUMTEXT NULL,
  graph_json MEDIUMTEXT NULL,
  created_at DATETIME NOT NULL,
  PRIMARY KEY (message_id),
  KEY idx_ai_message_conversation_time (conversation_id, created_at),
  KEY idx_ai_message_owner_time (owner_id, created_at),
  UNIQUE KEY uk_ai_message_request (conversation_id, request_key, role),
  CONSTRAINT fk_ai_message_conversation FOREIGN KEY (conversation_id)
    REFERENCES ai_conversation (conversation_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ai_workflow_version (
  workflow_version_id BIGINT NOT NULL AUTO_INCREMENT,
  name VARCHAR(100) NOT NULL,
  retrieval_mode VARCHAR(16) NOT NULL,
  version INT NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  definition_json MEDIUMTEXT NOT NULL,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL,
  published_at DATETIME NULL,
  PRIMARY KEY (workflow_version_id),
  UNIQUE KEY uk_ai_workflow_mode_version (retrieval_mode, version),
  KEY idx_ai_workflow_mode_status (retrieval_mode, status, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ai_workflow_run_step (
  run_step_id BIGINT NOT NULL AUTO_INCREMENT,
  conversation_id BIGINT NOT NULL,
  message_id BIGINT NULL,
  workflow_version_id BIGINT NOT NULL,
  owner_id BIGINT NOT NULL,
  step_code VARCHAR(32) NOT NULL,
  node_id VARCHAR(64) NULL,
  source_refs_json MEDIUMTEXT NULL,
  step_name VARCHAR(80) NOT NULL,
  status VARCHAR(16) NOT NULL,
  result_count INT NULL,
  detail VARCHAR(500) NULL,
  started_at DATETIME(3) NULL,
  finished_at DATETIME(3) NULL,
  duration_ms BIGINT NULL,
  PRIMARY KEY (run_step_id),
  KEY idx_ai_run_step_message (message_id, run_step_id),
  KEY idx_ai_run_step_owner_time (owner_id, started_at),
  CONSTRAINT fk_ai_run_step_conversation FOREIGN KEY (conversation_id)
    REFERENCES ai_conversation (conversation_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO ai_workflow_version
  (name, retrieval_mode, version, status, definition_json, created_at, published_at)
SELECT seed.name, seed.retrieval_mode, 1, 'PUBLISHED', seed.definition_json, NOW(), NOW()
FROM (
  SELECT 'MES 文档问答' AS name, 'RAG' AS retrieval_mode,
    '{"nodes":[{"id":"start","type":"START"},{"id":"route","type":"INTENT_ROUTE"},{"id":"guard","type":"PERMISSION_GUARD"},{"id":"mes","type":"MES_READ"},{"id":"rag","type":"RAG_RETRIEVE"},{"id":"llm","type":"LLM_GENERATE"},{"id":"cite","type":"CITATION_VALIDATE"},{"id":"end","type":"END"}],"edges":[["start","route"],["route","guard"],["guard","mes"],["mes","rag"],["rag","llm"],["llm","cite"],["cite","end"]]}' AS definition_json
  UNION ALL
  SELECT 'MES 图谱问答', 'GRAPHRAG',
    '{"nodes":[{"id":"start","type":"START"},{"id":"route","type":"INTENT_ROUTE"},{"id":"guard","type":"PERMISSION_GUARD"},{"id":"mes","type":"MES_READ"},{"id":"graph","type":"GRAPHRAG_RETRIEVE"},{"id":"llm","type":"LLM_GENERATE"},{"id":"cite","type":"CITATION_VALIDATE"},{"id":"end","type":"END"}],"edges":[["start","route"],["route","guard"],["guard","mes"],["mes","graph"],["graph","llm"],["llm","cite"],["cite","end"]]}'
  UNION ALL
  SELECT 'MES 融合问答', 'FUSED',
    '{"nodes":[{"id":"start","type":"START"},{"id":"route","type":"INTENT_ROUTE"},{"id":"guard","type":"PERMISSION_GUARD"},{"id":"mes","type":"MES_READ"},{"id":"rag","type":"RAG_RETRIEVE"},{"id":"graph","type":"GRAPHRAG_RETRIEVE"},{"id":"llm","type":"LLM_GENERATE"},{"id":"cite","type":"CITATION_VALIDATE"},{"id":"end","type":"END"}],"edges":[["start","route"],["route","guard"],["guard","mes"],["mes","rag"],["rag","graph"],["graph","llm"],["llm","cite"],["cite","end"]]}'
) seed
WHERE NOT EXISTS (
  SELECT 1 FROM ai_workflow_version current
  WHERE current.name = seed.name AND current.version = 1
);
