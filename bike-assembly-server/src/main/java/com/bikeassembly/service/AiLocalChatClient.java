package com.bikeassembly.service;

import com.bikeassembly.config.AiLocalEndpointValidator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.ByteArrayEntity;
import org.apache.hc.core5.util.Timeout;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Local-only chat completion client used for extracting private knowledge graphs. */
@Service
public class AiLocalChatClient implements AutoCloseable {
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final String baseUrl;
    private final String model;
    private final String apiKey;
    private final CloseableHttpClient http = HttpClients.custom()
            .setConnectionManager(PoolingHttpClientConnectionManagerBuilder.create()
                    .setDefaultConnectionConfig(ConnectionConfig.custom()
                            .setConnectTimeout(Timeout.ofSeconds(5)).build()).build())
            .disableRedirectHandling()
            .disableAutomaticRetries()
            .disableCookieManagement()
            .build();

    public AiLocalChatClient(ObjectMapper objectMapper,
                             @Value("${ai.local-chat.enabled:false}") boolean enabled,
                             @Value("${ai.local-chat.base-url:}") String baseUrl,
                             @Value("${ai.local-chat.model:}") String model,
                             @Value("${ai.local-chat.api-key:}") String apiKey) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        this.model = model == null ? "" : model.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    public boolean isConfigured() {
        if (!enabled || baseUrl.isBlank() || model.isBlank()) return false;
        try {
            AiLocalEndpointValidator.requireLocal(baseUrl);
            return true;
        } catch (IllegalStateException ignored) {
            return false;
        }
    }

    public String complete(String systemPrompt, String userPrompt, int maxTokens) throws IOException {
        HttpPost request = request(systemPrompt, userPrompt, maxTokens, false);
        return http.execute(request, response -> {
            if (response.getCode() < 200 || response.getCode() >= 300 || response.getEntity() == null) {
                throw new IOException("本地聊天模型请求失败，HTTP " + response.getCode());
            }
            JsonNode json;
            try (var input = response.getEntity().getContent()) {
                json = objectMapper.readTree(input);
            } catch (JsonProcessingException e) {
                throw new IOException("本地聊天模型返回的 JSON 无效");
            }
            String content = json.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) throw new IOException("本地聊天模型返回空内容");
            return content;
        });
    }

    public void stream(String systemPrompt, String userPrompt, int maxTokens,
                       Consumer<String> onDelta) throws IOException {
        HttpPost request = request(systemPrompt, userPrompt, maxTokens, true);
        http.execute(request, response -> {
            if (response.getCode() < 200 || response.getCode() >= 300 || response.getEntity() == null) {
                throw new IOException("本地聊天模型请求失败，HTTP " + response.getCode());
            }
            boolean receivedContent = false;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    response.getEntity().getContent(), java.nio.charset.StandardCharsets.UTF_8))) {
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
                        throw new IOException("本地聊天模型返回的流式 JSON 无效");
                    }
                    String delta = json.path("choices").path(0).path("delta").path("content").asText("");
                    if (!delta.isEmpty()) {
                        receivedContent = true;
                        onDelta.accept(delta);
                    }
                }
            }
            if (!receivedContent) throw new IOException("本地聊天模型未返回流式内容");
            return null;
        });
    }

    private HttpPost request(String systemPrompt, String userPrompt, int maxTokens, boolean stream) {
        if (!enabled || baseUrl.isBlank() || model.isBlank()) {
            throw new IllegalStateException("本地聊天模型未配置");
        }
        AiLocalEndpointValidator.requireLocal(baseUrl);
        URI endpoint = URI.create(baseUrl + "/chat/completions");
        HttpPost request = new HttpPost(endpoint);
        request.setConfig(RequestConfig.custom()
                .setConnectionRequestTimeout(Timeout.ofSeconds(5))
                .setResponseTimeout(Timeout.ofSeconds(120)).build());
        request.setHeader("Content-Type", "application/json");
        if (!apiKey.isBlank()) request.setHeader("Authorization", "Bearer " + apiKey);
        try {
            request.setEntity(new ByteArrayEntity(objectMapper.writeValueAsBytes(Map.of(
                "model", model,
                "reasoning_effort", "none",
                "stream", stream,
                "max_tokens", Math.max(1, Math.min(maxTokens, 4096)),
                "messages", List.of(Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)))), ContentType.APPLICATION_JSON));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("无法生成本地模型请求", e);
        }
        return request;
    }

    public String model() {
        return model;
    }

    public String testConnection() throws IOException {
        if (!isConfigured()) throw new IllegalStateException("本地聊天模型未配置或地址不安全");
        String response = complete("Reply with a short readiness confirmation.", "Reply with OK.", 8);
        return "本地聊天模型可用：" + model + "（" + response.trim() + "）";
    }

    @PreDestroy
    @Override
    public void close() throws IOException {
        http.close();
    }
}
