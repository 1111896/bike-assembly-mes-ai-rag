package com.bikeassembly.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bikeassembly.entity.AiTask;
import org.apache.ibatis.annotations.Mapper;
@Mapper
public interface AiTaskMapper extends BaseMapper<AiTask> {
    @org.apache.ibatis.annotations.Select("SELECT * FROM ai_task WHERE task_id=#{id} FOR UPDATE")
    AiTask lockTask(@org.apache.ibatis.annotations.Param("id") String id);
    @org.apache.ibatis.annotations.Select("SELECT * FROM ai_task WHERE conversation_id=#{conversation} AND owner_id=#{owner} FOR UPDATE")
    AiTask lockByConversation(@org.apache.ibatis.annotations.Param("conversation") Long conversation,
                              @org.apache.ibatis.annotations.Param("owner") Long owner);
}
