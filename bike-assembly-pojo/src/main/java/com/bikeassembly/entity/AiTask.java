package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("ai_task")
public class AiTask {
    @TableId(type = IdType.INPUT)
    private String taskId;
    private Long ownerId;
    private Long workspaceId;
    private Long conversationId;
    private String title;
    private String question;
    private String contextSnapshot;
    private String retrievalMode;
    private String provider;
    private String taskType;
    private String status;
    private String requestKey;
    private String requestHash;
    private String parentTaskId;
    private String dataScope;
    private String scopeFingerprint;
    private String stepsJson;
    private String content;
    private String resultJson;
    private String planId;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
}
