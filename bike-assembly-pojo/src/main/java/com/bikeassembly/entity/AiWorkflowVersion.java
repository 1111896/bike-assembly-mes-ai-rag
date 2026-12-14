package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ai_workflow_version")
public class AiWorkflowVersion {
    @TableId(type = IdType.AUTO)
    private Long workflowVersionId;
    private String name;
    private String retrievalMode;
    private Integer version;
    private String status;
    private String definitionJson;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime publishedAt;
}
