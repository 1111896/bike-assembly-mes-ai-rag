package com.bikeassembly.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AiWorkflowVersionVO {
    private Long workflowVersionId;
    private String name;
    private String retrievalMode;
    private Integer version;
    private String status;
    private AiWorkflowDefinitionVO definition;
    private LocalDateTime createdAt;
    private LocalDateTime publishedAt;
}
