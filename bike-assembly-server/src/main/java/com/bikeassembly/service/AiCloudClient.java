package com.bikeassembly.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.annotation.PreDestroy;
import org.apache.hc.client5.http.SystemDefaultDnsResolver;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.io.entity.ByteArrayEntity;
import org.apache.hc.core5.util.Timeout;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Service
public class AiCloudClient {
    private static final int MAX_OUTPUT_TOKENS = 4096;
    private final ObjectMapper objectMapper;
    private final AiLlmSettingsService settings;
    @Value("${ai.max-tokens:1200}")
    private int configuredMaxTokens = 1200;
    private final CloseableHttpClient http = HttpClients.custom()
            .setConnectionManager(PoolingHttpClientConnectionManagerBuilder.create()
                    .setDefaultConnectionConfig(ConnectionConfig.custom()
                            .setConnectTimeout(Timeout.ofSeconds(5)).build())
                    .setDnsResolver(new SystemDefaultDnsResolver() {
                        @Override
                        public InetAddress[] resolve(String host) throws UnknownHostException {
                            InetAddress[] addresses = super.resolve(host);
                            for (InetAddress address : addresses) {
                                if (!isPublicAddress(address)) {
                                    throw new UnknownHostException("LLM API 必须使用公网地址");
                                }
                            }
                            return addresses;
                        }
                    }).build())
            .disableRedirectHandling()
            .disableAutomaticRetries()
            .disableCookieManagement()
            .build();

    public AiCloudClient(ObjectMapper objectMapper, AiLlmSettingsService settings) {
        this.objectMapper = objectMapper;
        this.settings = settings;
    }

    public boolean isConfigured() {
        return settings.current().configured();
    }

    public String model() {
        return settings.current().model();
    }

    public String testConnection() throws IOException {
        var config = settings.current();
        String response = complete(config, "只回复 OK，不要包含其他文字。", "LLM API 连接测试", 12,
                boundedTokens(Math.min(12, configuredMaxTokens)));
        if (response.isBlank()) throw new IllegalStateException("LLM API 返回空内容");
        return config.model();
    }

    public String complete(String systemPrompt, String userPrompt) throws IOException {
        return complete(systemPrompt, userPrompt, configuredMaxTokens);
    }

    public String complete(String systemPrompt, String userPrompt, int maxTokens) throws IOException {
        return complete(settings.current(), systemPrompt, userPrompt, 120, boundedTokens(maxTokens));
    }

    private String complete(AiLlmSettingsService.ProviderConfig config, String systemPrompt,
                            String userPrompt, int timeoutSeconds, int maxTokens) throws IOException {
        return http.execute(request(config, systemPrompt, userPrompt, false, timeoutSeconds, maxTokens), response -> {
            try (var input = checkedEntity(response.getCode(), response.getEntity()).getContent()) {
                JsonNode json;
                try {
                    json = objectMapper.readTree(input);
                } catch (JsonProcessingException e) {
                    throw new IOException("LLM API 返回的 JSON 无效");
                }
                return json == null ? "" : json.path("choices").path(0).path("message").path("content").asText("");
            }
        });
    }

    public void stream(String systemPrompt, String userPrompt, Consumer<String> onDelta) throws IOException {
        stream(systemPrompt, userPrompt, configuredMaxTokens, onDelta);
    }

    public void stream(String systemPrompt, String userPrompt, int maxTokens,
                       Consumer<String> onDelta) throws IOException {
        http.execute(request(settings.current(), systemPrompt, userPrompt, true, 120,
                boundedTokens(maxTokens)), response -> {
            boolean receivedContent = false;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    checkedEntity(response.getCode(), response.getEntity()).getContent(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.startsWith("data:")) continue;
                    String data = line.substring(5).trim();
                    if ("[DONE]".equals(data)) break;
                    if (data.isEmpty()) continue;
                    JsonNode json;
                    try {
                        json = objectMapper.readTree(data);
                    } catch (JsonProcessingException e) {
                        throw new IOException("LLM API 返回的流式 JSON 无效");
                    }
                    String delta = json.path("choices").path(0).path("delta").path("content").asText("");
                    if (!delta.isEmpty()) {
                        receivedContent = true;
                        onDelta.accept(delta);
                    }
                }
            }
            if (!receivedContent) throw new IOException("LLM API 未返回流式内容");
            return null;
        });
    }

    private HttpPost request(AiLlmSettingsService.ProviderConfig config, String systemPrompt, String userPrompt,
                             boolean stream, int timeoutSeconds, int maxTokens) throws IOException {
        if (!config.configured()) throw new IllegalStateException("LLM API 尚未配置");
        HttpPost request = new HttpPost(config.completionsUri());
        request.setConfig(RequestConfig.custom()
                .setConnectionRequestTimeout(Timeout.ofSeconds(5))
                .setResponseTimeout(Timeout.ofSeconds(timeoutSeconds)).build());
        request.setHeader("Authorization", "Bearer " + config.apiKey());
        request.setEntity(new ByteArrayEntity(objectMapper.writeValueAsBytes(Map.of(
                "model", config.model(),
                "stream", stream,
                "max_tokens", maxTokens,
                "messages", List.of(Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)))), ContentType.APPLICATION_JSON));
        return request;
    }

    private int boundedTokens(int requested) {
        int configured = Math.max(1, Math.min(configuredMaxTokens, MAX_OUTPUT_TOKENS));
        return Math.max(1, Math.min(requested, configured));
    }

    private static HttpEntity checkedEntity(int status, HttpEntity entity) {
        if (status < 200 || status >= 300) throw new IllegalStateException("LLM API HTTP " + status);
        if (entity == null) throw new IllegalStateException("LLM API 返回空内容");
        return entity;
    }

    static boolean isPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) return false;
        byte[] bytes = address.getAddress();
        int first = Byte.toUnsignedInt(bytes[0]);
        int second = Byte.toUnsignedInt(bytes[1]);
        int third = Byte.toUnsignedInt(bytes[2]);
        if (bytes.length == 16) {
            // Global unicast only. Exclude transition and documentation ranges.
            return (first & 0xe0) == 0x20 && !(first == 0x20 && second == 0x02)
                    && !(first == 0x20 && second == 0x01 && (third < 0x02
                    || (third == 0x0d && Byte.toUnsignedInt(bytes[3]) == 0xb8)))
                    && !(first == 0x3f && (second & 0xf0) == 0xf0);
        }
        return first > 0 && first < 224 && !(first == 100 && second >= 64 && second <= 127)
                && !(first == 192 && ((second == 0 && (third == 0 || third == 2)) || (second == 88 && third == 99)))
                && !(first == 198 && (second == 18 || second == 19 || (second == 51 && third == 100)))
                && !(first == 203 && second == 0 && third == 113);
    }

    @PreDestroy
    void close() throws IOException {
        http.close();
    }
}
