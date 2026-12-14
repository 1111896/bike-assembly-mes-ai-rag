package com.bikeassembly.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class AiTaskRequest {
    private Long workspaceId;
    @NotBlank @Size(max = 120)
    private String title;
    @NotBlank @Size(max = 1200)
    private String question;
    @NotNull private AiQueryDTO.RetrievalMode retrievalMode = AiQueryDTO.RetrievalMode.FUSED;
    @NotNull private AiQueryDTO.Provider provider = AiQueryDTO.Provider.LOCAL;
    @Pattern(regexp = "ANALYSIS|PLAN") @NotBlank
    private String taskType = "ANALYSIS";
}
