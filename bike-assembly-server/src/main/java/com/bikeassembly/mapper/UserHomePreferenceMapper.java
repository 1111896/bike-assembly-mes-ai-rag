package com.bikeassembly.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bikeassembly.entity.UserHomePreference;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserHomePreferenceMapper extends BaseMapper<UserHomePreference> {
    @Select("SELECT * FROM user_home_preference WHERE user_id = #{userId}")
    UserHomePreference findByUserId(@Param("userId") Long userId);

    @Insert("INSERT INTO user_home_preference (user_id, shortcut_keys, updated_at) " +
            "VALUES (#{userId}, #{shortcutKeys}, NOW()) " +
            "ON DUPLICATE KEY UPDATE shortcut_keys = VALUES(shortcut_keys), updated_at = NOW()")
    int savePreference(UserHomePreference preference);
}
