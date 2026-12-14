package com.bikeassembly.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bikeassembly.entity.UserFaceTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserFaceTemplateMapper extends BaseMapper<UserFaceTemplate> {
    @Select("SELECT template_version FROM user_face_template WHERE user_id = #{userId}")
    String versionByUserId(Long userId);

    @Insert("""
            INSERT INTO user_face_template (user_id, embedding_ciphertext, consented_at, updated_at,
              template_version, enrollment_source, index_status, revoked)
            VALUES (#{userId}, #{embeddingCiphertext}, #{consentedAt}, #{updatedAt},
              #{templateVersion}, #{enrollmentSource}, 'PENDING', 0)
            ON DUPLICATE KEY UPDATE
              embedding_ciphertext = VALUES(embedding_ciphertext),
              consented_at = VALUES(consented_at),
              updated_at = VALUES(updated_at),
              template_version = VALUES(template_version), enrollment_source = VALUES(enrollment_source),
              index_status = 'PENDING', revoked = 0
            """)
    int upsertTemplate(UserFaceTemplate template);

    @Select("SELECT * FROM user_face_template WHERE user_id = #{userId} FOR UPDATE")
    UserFaceTemplate lockByUserId(Long userId);

    @Update("UPDATE user_face_template SET revoked = 1, embedding_ciphertext = X'', template_version = #{version}, index_status = 'PENDING', updated_at = NOW() WHERE user_id = #{userId}")
    int revokeTemplate(@Param("userId") Long userId, @Param("version") String version);

    @Update("UPDATE user_face_template SET index_status = #{status}, updated_at = updated_at WHERE user_id = #{userId} AND template_version = #{version}")
    int updateIndexStatus(@Param("userId") Long userId, @Param("version") String version, @Param("status") String status);
}
