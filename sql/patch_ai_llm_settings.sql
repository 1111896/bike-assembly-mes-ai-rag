CREATE TABLE IF NOT EXISTS ai_llm_settings (
    id TINYINT NOT NULL PRIMARY KEY,
    encrypted_config TEXT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
