package com.bikeassembly.vo;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class AiTaskVO {
    private String taskId;
    private Long workspaceId;
    private Long conversationId;
    private String title;
    private String question;
    private String contextSnapshot;
    private String retrievalMode;
    private String provider;
    private String taskType;
    private String status;
    private String parentTaskId;
    private String content;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private List<AiWorkflowRunStepVO> steps;
    private AiConversationMessageVO result;
    private AiPlanSuggestionVO plan;
    private List<Artifact> artifacts;
    public record Artifact(String artifactId, String title, String kind, String content) {}
}
