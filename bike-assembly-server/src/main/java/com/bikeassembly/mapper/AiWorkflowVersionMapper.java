package com.bikeassembly.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bikeassembly.entity.AiWorkflowVersion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface AiWorkflowVersionMapper extends BaseMapper<AiWorkflowVersion> {
    @Select("SELECT * FROM ai_workflow_version WHERE retrieval_mode = #{mode} ORDER BY version FOR UPDATE")
    List<AiWorkflowVersion> lockMode(@Param("mode") String mode);
}
