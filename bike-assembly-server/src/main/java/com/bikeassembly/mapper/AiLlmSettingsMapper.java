package com.bikeassembly.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AiLlmSettingsMapper {
    @Select("SELECT encrypted_config FROM ai_llm_settings WHERE id = 1")
    String load();

    @Insert("INSERT INTO ai_llm_settings (id, encrypted_config) VALUES (1, #{encryptedConfig}) "
            + "ON DUPLICATE KEY UPDATE encrypted_config = VALUES(encrypted_config)")
    int save(@Param("encryptedConfig") String encryptedConfig);
}
