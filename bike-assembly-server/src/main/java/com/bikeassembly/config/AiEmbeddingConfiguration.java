package com.bikeassembly.config;

import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiEmbeddingConfiguration {

    @Bean
    @ConditionalOnMissingBean(EmbeddingModel.class)
    public EmbeddingModel localEmbeddingModel(
            @Value("${spring.ai.openai.embedding.base-url:http://localhost:11434/v1}") String baseUrl,
            @Value("${spring.ai.openai.embedding.api-key:ollama}") String apiKey,
            @Value("${spring.ai.openai.embedding.embeddings-path:/embeddings}") String embeddingsPath,
            @Value("${spring.ai.openai.embedding.options.model:bge-m3}") String model) {
        AiLocalEndpointValidator.requireLocal(baseUrl);
        OpenAiApi api = OpenAiApi.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .embeddingsPath(embeddingsPath)
                .build();
        OpenAiEmbeddingOptions options = OpenAiEmbeddingOptions.builder()
                .model(model)
                .build();
        return new OpenAiEmbeddingModel(api, MetadataMode.EMBED, options);
    }
}
