package com.bikeassembly.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@lombok.NoArgsConstructor
@lombok.AllArgsConstructor
public class AiConversationMessageVO {
    private Long messageId;
    private String role;
    private String content;
    private String retrievalMode;
    private Long workflowVersionId;
    private String status;
    private List<String> sources;
    private List<KnowledgeGraphNodeVO> graphNodes;
    private List<KnowledgeGraphEdgeVO> graphEdges;
    private List<AiWorkflowRunStepVO> runSteps;
    private LocalDateTime createdAt;
}
