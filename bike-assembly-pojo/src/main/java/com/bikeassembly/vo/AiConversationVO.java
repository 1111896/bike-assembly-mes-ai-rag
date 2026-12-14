package com.bikeassembly.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class AiConversationVO {
    private Long conversationId;
    private String title;
    private String retrievalMode;
    private Long workflowVersionId;
    private Integer workflowVersion;
    private AiWorkflowDefinitionVO workflowDefinition;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<AiConversationMessageVO> messages;
}
