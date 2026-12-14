package com.bikeassembly.vo;

import lombok.Builder;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@lombok.NoArgsConstructor
@lombok.AllArgsConstructor
public class AiWorkflowRunStepVO {
    private String nodeId;
    private String stepCode;
    private String stepName;
    private String status;
    private Integer resultCount;
    private String detail;
    private Long durationMs;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private List<String> sourceRefs;
}
