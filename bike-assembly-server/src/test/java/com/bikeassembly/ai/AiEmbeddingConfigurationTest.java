package com.bikeassembly.ai;

import com.bikeassembly.config.AiEmbeddingConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class AiEmbeddingConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(AiEmbeddingConfiguration.class)
            .withPropertyValues(
                    "spring.ai.openai.embedding.base-url=http://embedding-cpu:8000/v1",
                    "spring.ai.openai.embedding.api-key=ollama",
                    "spring.ai.openai.embedding.options.model=bge-m3");

    @Test
    void createsOnlyTheLocalEmbeddingClientWithoutCloudChatCredentials() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(EmbeddingModel.class);
            assertThat(context).doesNotHaveBean(ChatModel.class);
        });
    }
}
