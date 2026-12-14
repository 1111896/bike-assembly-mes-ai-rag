package com.bikeassembly.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bikeassembly.entity.AiTaskAction;
import org.apache.ibatis.annotations.*;
@Mapper
public interface AiTaskActionMapper extends BaseMapper<AiTaskAction> {
    @Select("SELECT * FROM ai_task_action WHERE action_id=#{id} AND owner_id=#{owner} FOR UPDATE")
    AiTaskAction lockOwned(@Param("id") String id, @Param("owner") Long owner);
}
