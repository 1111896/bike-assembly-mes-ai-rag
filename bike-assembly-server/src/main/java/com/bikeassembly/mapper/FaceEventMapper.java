package com.bikeassembly.mapper;

import com.bikeassembly.vo.FaceEventVO;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface FaceEventMapper {
    @Insert("INSERT INTO user_face_event (user_id, actor_id, action, result, template_version) VALUES (#{userId}, #{actorId}, #{action}, #{result}, #{version})")
    int append(@Param("userId") Long userId, @Param("actorId") Long actorId,
               @Param("action") String action, @Param("result") String result, @Param("version") String version);

    @Select("SELECT action, result, CASE WHEN actor_id = user_id THEN '本人' WHEN actor_id IS NULL THEN '系统/未验证身份' ELSE '管理员' END AS operator, occurred_at FROM user_face_event WHERE user_id = #{userId} ORDER BY occurred_at DESC, event_id DESC LIMIT 20")
    List<FaceEventVO> recent(Long userId);
}
