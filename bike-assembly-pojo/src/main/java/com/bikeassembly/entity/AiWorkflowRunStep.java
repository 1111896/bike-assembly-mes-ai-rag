package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ai_workflow_run_step")
public class AiWorkflowRunStep {
    @TableId(type = IdType.AUTO)
    private Long runStepId;
    private Long conversationId;
    private Long messageId;
    private Long workflowVersionId;
    private Long ownerId;
    private String stepCode;
    private String nodeId;
    private String sourceRefsJson;
    private String stepName;
    private String status;
    private Integer resultCount;
    private String detail;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private Long durationMs;
}
