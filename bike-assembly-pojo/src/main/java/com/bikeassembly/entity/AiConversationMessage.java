package com.bikeassembly.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ai_conversation_message")
public class AiConversationMessage {
    @TableId(type = IdType.AUTO)
    private Long messageId;
    private Long conversationId;
    private Long ownerId;
    private String role;
    private String content;
    private String retrievalMode;
    private Long workflowVersionId;
    private String status;
    private Long replyToMessageId;
    private String requestKey;
    private String requestHash;
    private String sourcesJson;
    private String graphJson;
    private LocalDateTime createdAt;
}
