package com.bikeassembly.service;

import com.bikeassembly.vo.AiModelStatusVO;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.springframework.test.util.ReflectionTestUtils;

class AiModelManagementServiceTest {
    @Test
    void statusChecksTheConfiguredEmbeddingModelAndReportsCloudLlm() {
        ObjectProvider<EmbeddingModel> provider = mock(ObjectProvider.class);
        EmbeddingModel embedding = mock(EmbeddingModel.class);
        AiLlmSettingsService settings = mock(AiLlmSettingsService.class);
        when(provider.getIfAvailable()).thenReturn(embedding);
        when(embedding.embed(anyString())).thenReturn(new float[1024]);
        when(settings.current()).thenReturn(new AiLlmSettingsService.ProviderConfig(
                "https://api.example.org/v1", "external-model", "api-key", true));
        AiModelManagementService service = new AiModelManagementService(provider, settings, environment());

        AiModelStatusVO status = service.status();

        assertThat(status.isAvailable()).isTrue();
        assertThat(status.getMessage()).contains("1024");
        assertThat(status.getEmbeddingModel()).isEqualTo("bge-m3");
        assertThat(status.getCloudModel()).isEqualTo("external-model");
        assertThat(status.isCloudConfigured()).isTrue();
    }

    @Test
    void statusReportsUnavailableWhenLocalEmbeddingIsMissing() {
        ObjectProvider<EmbeddingModel> provider = mock(ObjectProvider.class);
        AiLlmSettingsService settings = mock(AiLlmSettingsService.class);
        when(provider.getIfAvailable()).thenReturn(null);
        when(settings.current()).thenReturn(new AiLlmSettingsService.ProviderConfig("", "", "", false));
        AiModelManagementService service = new AiModelManagementService(provider, settings, environment());

        AiModelStatusVO status = service.status();

        assertThat(status.isAvailable()).isFalse();
        assertThat(status.getMessage()).contains("未配置本地 Embedding");
    }

    @Test
    void localChatProbeUpdatesReadinessOnlyAfterARealConnectionTest() throws Exception {
        ObjectProvider<EmbeddingModel> provider = mock(ObjectProvider.class);
        AiLlmSettingsService settings = mock(AiLlmSettingsService.class);
        AiLocalChatClient local = mock(AiLocalChatClient.class);
        when(settings.current()).thenReturn(new AiLlmSettingsService.ProviderConfig("", "", "", false));
        when(local.isConfigured()).thenReturn(true);
        when(local.model()).thenReturn("qwen-local");
        when(local.testConnection()).thenReturn("本地聊天模型可用：qwen-local");
        AiModelManagementService service = new AiModelManagementService(provider, settings, environment());
        ReflectionTestUtils.setField(service, "localChatClient", local);

        var before = service.status();
        var after = service.testLocalChat();

        assertThat(before.isLocalChatConfigured()).isTrue();
        assertThat(before.isLocalChatAvailable()).isFalse();
        assertThat(after.isLocalChatAvailable()).isTrue();
        assertThat(after.getLocalChatModel()).isEqualTo("qwen-local");
        verify(local).testConnection();
    }

    @Test
    void failedLocalChatProbeDoesNotReportAvailability() throws Exception {
        ObjectProvider<EmbeddingModel> provider = mock(ObjectProvider.class);
        AiLlmSettingsService settings = mock(AiLlmSettingsService.class);
        AiLocalChatClient local = mock(AiLocalChatClient.class);
        when(settings.current()).thenReturn(new AiLlmSettingsService.ProviderConfig("", "", "", false));
        when(local.isConfigured()).thenReturn(true);
        doThrow(new java.io.IOException("offline")).when(local).testConnection();
        AiModelManagementService service = new AiModelManagementService(provider, settings, environment());
        ReflectionTestUtils.setField(service, "localChatClient", local);

        assertThrows(IllegalStateException.class, service::testLocalChat);
        assertThat(service.status().isLocalChatAvailable()).isFalse();
    }

    private MockEnvironment environment() {
        return new MockEnvironment()
                .withProperty("ai.pgvector.dimensions", "1024")
                .withProperty("spring.ai.openai.embedding.options.model", "bge-m3");
    }
}
