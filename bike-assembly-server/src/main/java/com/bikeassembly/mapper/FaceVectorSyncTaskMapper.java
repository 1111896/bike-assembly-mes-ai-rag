package com.bikeassembly.mapper;

import com.bikeassembly.entity.FaceVectorSyncTask;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface FaceVectorSyncTaskMapper {
    @Select("SELECT * FROM face_vector_sync_task WHERE user_id = #{userId}")
    FaceVectorSyncTask findByUserId(Long userId);

    @Insert("INSERT INTO face_vector_sync_task (user_id, template_version, operation, attempts, next_attempt_at) VALUES (#{userId}, #{version}, #{operation}, 0, NOW()) ON DUPLICATE KEY UPDATE template_version = VALUES(template_version), operation = VALUES(operation), attempts = 0, next_attempt_at = NOW()")
    int enqueue(@Param("userId") Long userId, @Param("version") String version, @Param("operation") String operation);

    @Select("SELECT * FROM face_vector_sync_task WHERE next_attempt_at <= NOW() ORDER BY next_attempt_at, user_id LIMIT 20")
    List<FaceVectorSyncTask> dueTasks();

    @Select("SELECT * FROM face_vector_sync_task WHERE user_id = #{userId} FOR UPDATE")
    FaceVectorSyncTask lockByUserId(Long userId);

    @Delete("DELETE FROM face_vector_sync_task WHERE user_id = #{userId} AND template_version = #{version}")
    int complete(@Param("userId") Long userId, @Param("version") String version);

    @Update("UPDATE face_vector_sync_task SET template_version = #{version}, operation = #{operation}, attempts = 0, next_attempt_at = NOW() WHERE user_id = #{userId}")
    int reconcile(@Param("userId") Long userId, @Param("version") String version, @Param("operation") String operation);

    @Update("UPDATE face_vector_sync_task SET attempts = attempts + 1, next_attempt_at = TIMESTAMPADD(SECOND, #{delay}, NOW()) WHERE user_id = #{userId} AND template_version = #{version}")
    int retry(@Param("userId") Long userId, @Param("version") String version, @Param("delay") int delay);
}
