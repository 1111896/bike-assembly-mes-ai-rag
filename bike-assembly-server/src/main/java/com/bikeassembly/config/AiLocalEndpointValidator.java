package com.bikeassembly.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Locale;
import java.util.Set;

@Component
public class AiLocalEndpointValidator {
    private static final Set<String> LOCAL_HOSTS = Set.of(
            "localhost", "127.0.0.1", "::1", "host.docker.internal",
            "ollama", "embedding", "embedding-cpu");

    private final String embeddingUrl;

    public AiLocalEndpointValidator(
            @Value("${spring.ai.openai.embedding.base-url:http://localhost:11434/v1}") String embeddingUrl) {
        this.embeddingUrl = embeddingUrl;
    }

    @PostConstruct
    public void validate() {
        requireLocal(embeddingUrl);
    }

    public static void requireLocal(String value) {
        URI uri;
        try {
            uri = URI.create(value);
        } catch (Exception e) {
            throw new IllegalStateException("本地 AI 服务地址格式无效");
        }
        String host = uri.getHost();
        if (!"http".equalsIgnoreCase(uri.getScheme()) || host == null
                || !LOCAL_HOSTS.contains(host.toLowerCase(Locale.ROOT))) {
            throw new IllegalStateException("聊天和 Embedding 地址必须指向本地白名单服务；云端仅允许通过公共资料路由");
        }
    }
}
