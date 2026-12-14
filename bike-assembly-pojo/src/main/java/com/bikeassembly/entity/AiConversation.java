package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ai_conversation")
public class AiConversation {
    @TableId(type = IdType.AUTO)
    private Long conversationId;
    private Long ownerId;
    private String title;
    private String retrievalMode;
    private Long workflowVersionId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
