-- Existing databases: apply patch_ai_workbench.sql first, then this idempotent upgrade.
-- Existing published definitions and their version identifiers remain immutable.
SET NAMES utf8mb4;
DROP PROCEDURE IF EXISTS upgrade_ai_workbench_v2;
DELIMITER $$
CREATE PROCEDURE upgrade_ai_workbench_v2()
BEGIN
  IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='ai_workflow_version' AND index_name='uk_ai_workflow_name_version') THEN
    ALTER TABLE ai_workflow_version DROP INDEX uk_ai_workflow_name_version,
      ADD UNIQUE KEY uk_ai_workflow_mode_version (retrieval_mode, version);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='ai_conversation_message' AND column_name='reply_to_message_id') THEN
    ALTER TABLE ai_conversation_message ADD COLUMN reply_to_message_id BIGINT NULL,
      ADD COLUMN request_key VARCHAR(128) NULL, ADD COLUMN request_hash VARCHAR(64) NULL,
      ADD UNIQUE KEY uk_ai_message_request (conversation_id, request_key, role);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='ai_workflow_run_step' AND column_name='node_id') THEN
    ALTER TABLE ai_workflow_run_step ADD COLUMN node_id VARCHAR(64) NULL,
      ADD COLUMN source_refs_json MEDIUMTEXT NULL, MODIFY started_at DATETIME(3) NULL, MODIFY finished_at DATETIME(3) NULL;
  END IF;
END$$
DELIMITER ;
CALL upgrade_ai_workbench_v2();
DROP PROCEDURE upgrade_ai_workbench_v2;

-- Repair only the early v1 system seeds, by publishing a NEW version. Custom flows are untouched.
DROP TEMPORARY TABLE IF EXISTS ai_workbench_upgrade_candidates;
CREATE TEMPORARY TABLE ai_workbench_upgrade_candidates AS
SELECT workflow_version_id, name, retrieval_mode, definition_json
FROM ai_workflow_version v
WHERE version=1 AND status='PUBLISHED'
  AND name IN ('MES 文档问答', 'MES 图谱问答', 'MES 融合问答')
  AND (JSON_CONTAINS(definition_json, JSON_ARRAY('route','guard'), '$.edges')
       OR JSON_CONTAINS(definition_json, JSON_ARRAY('route','mes'), '$.edges'));

START TRANSACTION;
INSERT INTO ai_workflow_version (name, retrieval_mode, version, status, definition_json, created_at, published_at)
SELECT name, retrieval_mode, 2, 'PUBLISHED',
  JSON_SET(definition_json, '$.edges', CASE retrieval_mode
    WHEN 'RAG' THEN JSON_ARRAY(JSON_ARRAY('start','guard'),JSON_ARRAY('guard','route'),JSON_ARRAY('route','mes'),JSON_ARRAY('mes','rag'),JSON_ARRAY('rag','llm'),JSON_ARRAY('llm','cite'),JSON_ARRAY('cite','end'))
    WHEN 'GRAPHRAG' THEN JSON_ARRAY(JSON_ARRAY('start','guard'),JSON_ARRAY('guard','route'),JSON_ARRAY('route','mes'),JSON_ARRAY('mes','graph'),JSON_ARRAY('graph','llm'),JSON_ARRAY('llm','cite'),JSON_ARRAY('cite','end'))
    ELSE JSON_ARRAY(JSON_ARRAY('start','guard'),JSON_ARRAY('guard','route'),JSON_ARRAY('route','mes'),JSON_ARRAY('mes','rag'),JSON_ARRAY('mes','graph'),JSON_ARRAY('rag','llm'),JSON_ARRAY('graph','llm'),JSON_ARRAY('llm','cite'),JSON_ARRAY('cite','end'))
  END), NOW(), NOW()
FROM ai_workbench_upgrade_candidates c
WHERE NOT EXISTS (SELECT 1 FROM ai_workflow_version other WHERE other.retrieval_mode=c.retrieval_mode AND other.version>1);
UPDATE ai_workflow_version old_version
JOIN ai_workbench_upgrade_candidates c ON c.workflow_version_id=old_version.workflow_version_id
JOIN ai_workflow_version new_version ON new_version.retrieval_mode=c.retrieval_mode AND new_version.version=2 AND new_version.status='PUBLISHED'
SET old_version.status='ARCHIVED';
COMMIT;
DROP TEMPORARY TABLE ai_workbench_upgrade_candidates;
