package com.bikeassembly.service;

import com.bikeassembly.vo.AiModelStatusVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class AiModelManagementService {
    private final ObjectProvider<EmbeddingModel> embeddingModelProvider;
    private final AiLlmSettingsService llmSettings;
    private final int embeddingDimensions;
    private final String embeddingModelName;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AiLocalChatClient localChatClient;
    private volatile boolean localChatAvailable;
    private volatile String localChatMessage = "尚未测试本地聊天模型";

    public AiModelManagementService(ObjectProvider<EmbeddingModel> embeddingModelProvider,
                                    AiLlmSettingsService llmSettings,
                                    Environment environment) {
        this.embeddingModelProvider = embeddingModelProvider;
        this.llmSettings = llmSettings;
        this.embeddingDimensions = environment.getProperty("ai.pgvector.dimensions", Integer.class, 1024);
        this.embeddingModelName = environment.getProperty(
                "spring.ai.openai.embedding.options.model", "bge-m3");
    }

    public AiModelStatusVO status() {
        var cloud = llmSettings.current();
        boolean embeddingAvailable = false;
        String message;
        try {
            int dimensions = testEmbedding();
            embeddingAvailable = true;
            message = "本地 Embedding 服务就绪（" + dimensions + " 维）";
        } catch (IllegalStateException e) {
            message = e.getMessage();
            log.warn("Embedding 状态检查失败: {}", e.getClass().getSimpleName());
        }

        return AiModelStatusVO.builder()
                .available(embeddingAvailable)
                .message(message)
                .embeddingModel(embeddingModelName)
                .cloudModel(cloud.model())
                .cloudConfigured(cloud.configured())
                .embeddingDimensions(embeddingDimensions)
                .localChatModel(localChatClient == null ? "" : localChatClient.model())
                .localChatConfigured(localChatClient != null && localChatClient.isConfigured())
                .localChatAvailable(localChatAvailable)
                .localChatMessage(localChatMessage)
                .build();
    }

    public AiModelStatusVO testLocalChat() {
        if (localChatClient == null || !localChatClient.isConfigured()) {
            localChatAvailable = false;
            localChatMessage = "本地聊天模型未配置或地址不安全";
            throw new IllegalStateException(localChatMessage);
        }
        try {
            localChatMessage = localChatClient.testConnection();
            localChatAvailable = true;
            return status();
        } catch (Exception e) {
            localChatAvailable = false;
            localChatMessage = "本地聊天模型连接失败，请检查本地服务和模型配置";
            throw new IllegalStateException(localChatMessage, e);
        }
    }

    public int testEmbedding() {
        EmbeddingModel embeddingModel = embeddingModelProvider.getIfAvailable();
        if (embeddingModel == null) throw new IllegalStateException("未配置本地 Embedding 模型");
        float[] vector;
        try {
            vector = embeddingModel.embed("MES embedding readiness check");
        } catch (Exception e) {
            log.warn("Embedding 连通性检测失败: {}", e.getClass().getSimpleName());
            throw new IllegalStateException("本地 Embedding 不可用，请检查服务与模型配置", e);
        }
        if (vector == null || vector.length == 0) throw new IllegalStateException("Embedding 返回空向量");
        for (float value : vector) {
            if (!Float.isFinite(value)) throw new IllegalStateException("Embedding 返回无效向量");
        }
        if (embeddingDimensions > 0 && vector.length != embeddingDimensions) {
            throw new IllegalStateException("Embedding 维度不匹配：期望 "
                    + embeddingDimensions + "，实际 " + vector.length);
        }
        return vector.length;
    }

}
