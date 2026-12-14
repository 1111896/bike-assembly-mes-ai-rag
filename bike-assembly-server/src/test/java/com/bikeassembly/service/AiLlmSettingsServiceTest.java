package com.bikeassembly.service;

import com.bikeassembly.mapper.AiLlmSettingsMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiLlmSettingsServiceTest {
    private static final String SETTINGS_SECRET = "test-settings-secret";
    private static final String ADMIN_SECRET = "test-admin-secret";
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void savesEncryptedConfigurationAndCanReadItAfterServiceRestart() throws Exception {
        AtomicReference<String> stored = new AtomicReference<>();
        AiLlmSettingsMapper mapper = mapper(stored);
        AiLlmSettingsService service = settings(mapper);

        var view = service.save("https://api.example.org/v1/chat/completions", "external-model", "test-api-key");

        assertThat(view).satisfies(value -> {
            assertThat(value.baseUrl()).isEqualTo("https://api.example.org/v1");
            assertThat(value.model()).isEqualTo("external-model");
            assertThat(value.enabled()).isTrue();
            assertThat(value.hasApiKey()).isTrue();
            assertThat(value.configured()).isTrue();
        });
        assertThat(stored.get()).isNotNull().doesNotContain("test-api-key");
        assertThat(json.writeValueAsString(view)).doesNotContain("test-api-key").doesNotContain("apiKey");

        var restarted = settings(mapper);
        assertThat(restarted.current().apiKey()).isEqualTo("test-api-key");
        assertThat(restarted.current().completionsUri().toString())
                .isEqualTo("https://api.example.org/v1/chat/completions");
    }

    @Test
    void blankKeyKeepsSavedSecretButChangingEndpointRequiresANewKey() {
        AtomicReference<String> stored = new AtomicReference<>();
        AiLlmSettingsMapper mapper = mapper(stored);
        AiLlmSettingsService service = settings(mapper);
        service.save("https://api.example.org/v1", "first-model", "test-api-key");

        service.save("https://api.example.org/v1", "second-model", "");

        assertThat(service.current().model()).isEqualTo("second-model");
        assertThat(service.current().apiKey()).isEqualTo("test-api-key");
        assertThatThrownBy(() -> service.save("https://other.example.org/v1", "third-model", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("请填写 API 密钥");
    }

    @Test
    void rejectsUnsafeApiUrlSchemesAndCredentials() {
        assertThat(AiLlmSettingsService.normalizeUrl("https://api.example.org/v1/"))
                .isEqualTo("https://api.example.org/v1");
        assertThatThrownBy(() -> AiLlmSettingsService.normalizeUrl("http://api.example.org/v1"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AiLlmSettingsService.normalizeUrl("https://user@api.example.org/v1"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cloudClientRejectsNonPublicAddresses() throws Exception {
        assertThat(AiCloudClient.isPublicAddress(InetAddress.getByName("127.0.0.1"))).isFalse();
        assertThat(AiCloudClient.isPublicAddress(InetAddress.getByName("169.254.169.254"))).isFalse();
        assertThat(AiCloudClient.isPublicAddress(InetAddress.getByName("100.64.0.1"))).isFalse();
        assertThat(AiCloudClient.isPublicAddress(InetAddress.getByName("fd00::1"))).isFalse();
        assertThat(AiCloudClient.isPublicAddress(InetAddress.getByName("1.1.1.1"))).isTrue();
        assertThat(AiCloudClient.isPublicAddress(InetAddress.getByName("2606:4700::1111"))).isTrue();
    }

    private AiLlmSettingsMapper mapper(AtomicReference<String> stored) {
        AiLlmSettingsMapper mapper = mock(AiLlmSettingsMapper.class);
        when(mapper.load()).thenAnswer(invocation -> stored.get());
        when(mapper.save(anyString())).thenAnswer(invocation -> {
            stored.set(invocation.getArgument(0));
            return 1;
        });
        return mapper;
    }

    private AiLlmSettingsService settings(AiLlmSettingsMapper mapper) {
        return new AiLlmSettingsService(mapper, json, SETTINGS_SECRET, ADMIN_SECRET,
                true, "", "", "");
    }
}
