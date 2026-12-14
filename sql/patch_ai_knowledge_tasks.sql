-- Additive task metadata. Unclassified legacy rows are deliberately not exposed.
SET @sql = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE ai_knowledge_index_task
            ADD COLUMN operation VARCHAR(24) NULL,
            ADD COLUMN document_id BIGINT NULL,
            ADD COLUMN scope VARCHAR(16) NULL,
            ADD COLUMN owner_id BIGINT NULL,
            ADD COLUMN source VARCHAR(1024) NULL,
            ADD COLUMN document_version VARCHAR(64) NULL,
            ADD COLUMN embedding_model VARCHAR(128) NULL,
            ADD COLUMN retry_of VARCHAR(64) NULL,
            ADD INDEX idx_ai_task_operation_time (operation, created_at)',
        'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'ai_knowledge_index_task'
      AND column_name = 'operation'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @doc_sql = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE ai_knowledge_document
            ADD COLUMN replacement_of BIGINT NULL,
            ADD COLUMN active_task_id VARCHAR(64) NULL,
            ADD INDEX idx_ai_document_active_task (active_task_id)',
        'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'ai_knowledge_document'
      AND column_name = 'replacement_of'
);
PREPARE stmt FROM @doc_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @key_sql = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE ai_knowledge_index_task ADD COLUMN idempotency_key VARCHAR(128) NULL',
        'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'ai_knowledge_index_task'
      AND column_name = 'idempotency_key'
);
PREPARE stmt FROM @key_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Replacement tasks retain the previous document while a new index is prepared.
-- Check this independently: databases with older task metadata already have operation.
SET @previous_doc_sql = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE ai_knowledge_index_task ADD COLUMN previous_document_id BIGINT NULL',
        'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'ai_knowledge_index_task'
      AND column_name = 'previous_document_id'
);
PREPARE stmt FROM @previous_doc_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
