package com.bikeassembly.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

@Data
public class AiQueryDTO implements Serializable {
    @NotBlank(message = "问题不能为空")
    @Size(max = 2000, message = "问题不能超过2000个字符")
    private String question;
    private Integer days = 7;
    @Size(max = 64, message = "会话 ID 不能超过64个字符")
    private String sessionId;
    private Long conversationId;
    private Long workflowVersionId;
    private RetrievalMode retrievalMode = RetrievalMode.RAG;
    private Provider provider = Provider.CLOUD;
    @Min(value = 1, message = "生成 token 数必须大于0")
    @Max(value = 4096, message = "生成 token 数不能超过4096")
    private Integer maxTokens = 1200;

    public enum RetrievalMode {
        RAG,
        GRAPHRAG,
        FUSED
    }

    public enum Provider {
        LOCAL,
        CLOUD
    }
}
