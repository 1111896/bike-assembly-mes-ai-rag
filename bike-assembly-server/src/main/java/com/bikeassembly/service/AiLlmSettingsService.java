package com.bikeassembly.service;

import com.bikeassembly.mapper.AiLlmSettingsMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

@Service
@Slf4j
public class AiLlmSettingsService {
    private static final String CHAT_PATH = "/chat/completions";
    private static final int NONCE_BYTES = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AiLlmSettingsMapper mapper;
    private final ObjectMapper objectMapper;
    private final String encryptionSecret;
    private final ProviderConfig environment;

    public AiLlmSettingsService(AiLlmSettingsMapper mapper, ObjectMapper objectMapper,
                                @Value("${AI_LLM_SETTINGS_SECRET:}") String settingsSecret,
                                @Value("${bike.jwt.admin.secret-key:}") String adminSecret,
                                @Value("${ai.cloud.enabled:false}") boolean enabled,
                                @Value("${ai.cloud.base-url:}") String baseUrl,
                                @Value("${ai.cloud.model:}") String model,
                                @Value("${ai.cloud.api-key:}") String apiKey) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
        this.encryptionSecret = settingsSecret.isBlank() ? adminSecret : settingsSecret;
        String normalizedUrl = "";
        if (!baseUrl.isBlank()) {
            try {
                normalizedUrl = normalizeUrl(baseUrl);
            } catch (IllegalArgumentException e) {
                log.warn("部署配置中的 LLM API 地址无效");
            }
        }
        this.environment = new ProviderConfig(normalizedUrl, model.trim(), apiKey.trim(), enabled);
    }

    public Settings settings() {
        ProviderConfig saved = loadSaved();
        return view(saved == null ? environment : saved);
    }

    public Settings save(String baseUrl, String model, String apiKey) {
        String url = normalizeUrl(baseUrl);
        String modelId = model == null ? "" : model.trim();
        if (modelId.isEmpty() || modelId.length() > 255 || modelId.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("请输入有效的模型名称");
        }
        String key = apiKey == null ? "" : apiKey.trim();
        if (key.isEmpty()) {
            ProviderConfig previous = loadSaved();
            if (previous == null) previous = environment;
            if (!url.equals(previous.baseUrl()) || previous.apiKey().isBlank()) {
                throw new IllegalArgumentException("首次配置或更换 API 地址时，请填写 API 密钥");
            }
            key = previous.apiKey();
        }
        if (key.length() > 4096 || key.chars().anyMatch(c -> c < 33 || c > 126)) {
            throw new IllegalArgumentException("API 密钥格式无效");
        }
        ProviderConfig config = new ProviderConfig(url, modelId, key, environment.enabled());
        try {
            mapper.save(encrypt(config));
        } catch (BadSqlGrammarException e) {
            if (missingTable(e)) throw new IllegalStateException("LLM 配置表尚未初始化");
            throw e;
        }
        return view(config);
    }

    ProviderConfig current() {
        try {
            ProviderConfig saved = loadSaved();
            return saved == null ? environment : saved;
        } catch (IllegalStateException e) {
            log.warn("无法读取已保存的 LLM 配置，请检查加密密钥或重新保存");
            return new ProviderConfig("", "", "", false);
        }
    }

    private ProviderConfig loadSaved() {
        String encrypted;
        try {
            encrypted = mapper.load();
        } catch (BadSqlGrammarException e) {
            if (missingTable(e)) return null;
            throw e;
        }
        if (encrypted == null) return null;
        try {
            ByteBuffer payload = ByteBuffer.wrap(Base64.getDecoder().decode(encrypted));
            byte[] nonce = new byte[NONCE_BYTES];
            payload.get(nonce);
            Cipher cipher = cipher(Cipher.DECRYPT_MODE, nonce);
            ProviderConfig saved = objectMapper.readValue(
                    cipher.doFinal(payload.array(), NONCE_BYTES, payload.remaining()), ProviderConfig.class);
            return new ProviderConfig(saved.baseUrl(), saved.model(), saved.apiKey(), environment.enabled());
        } catch (Exception e) {
            throw new IllegalStateException("无法读取已保存的 LLM 配置，请重新填写密钥并保存");
        }
    }

    private String encrypt(ProviderConfig config) {
        try {
            byte[] nonce = new byte[NONCE_BYTES];
            RANDOM.nextBytes(nonce);
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, nonce)
                    .doFinal(objectMapper.writeValueAsBytes(config));
            return Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(nonce.length + encrypted.length).put(nonce).put(encrypted).array());
        } catch (Exception e) {
            throw new IllegalStateException("无法加密 LLM 配置，请检查服务端加密密钥");
        }
    }

    private Cipher cipher(int mode, byte[] nonce) throws Exception {
        Mac derivation = Mac.getInstance("HmacSHA256");
        derivation.init(new SecretKeySpec(encryptionSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] key = derivation.doFinal("mes-ai-llm-settings-v1".getBytes(StandardCharsets.UTF_8));
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        return cipher;
    }

    static String normalizeUrl(String value) {
        String input = value == null ? "" : value.trim();
        if (input.length() <= 2048) {
            try {
                URI uri = URI.create(input);
                String host = uri.getHost();
                if ("https".equalsIgnoreCase(uri.getScheme()) && host != null
                        && uri.getRawUserInfo() == null && uri.getRawQuery() == null && uri.getRawFragment() == null
                        && (uri.getPort() == -1 || (uri.getPort() > 0 && uri.getPort() <= 65535))) {
                    String path = uri.normalize().getRawPath().replaceAll("/+$", "");
                    if (path.endsWith(CHAT_PATH)) path = path.substring(0, path.length() - CHAT_PATH.length());
                    int port = uri.getPort();
                    return "https://" + host.toLowerCase(Locale.ROOT)
                            + (port == -1 || port == 443 ? "" : ":" + port) + path;
                }
            } catch (IllegalArgumentException ignored) {
                // Do not include pasted URLs in error messages.
            }
        }
        throw new IllegalArgumentException("请输入有效的 HTTPS API 地址，地址中不能包含账号、查询参数或片段");
    }

    private static boolean missingTable(BadSqlGrammarException e) {
        return e.getSQLException() != null && e.getSQLException().getErrorCode() == 1146;
    }

    private static Settings view(ProviderConfig config) {
        return new Settings(config.baseUrl(), config.model(), config.enabled(),
                !config.apiKey().isBlank(), config.configured());
    }

    public record Settings(String baseUrl, String model, boolean enabled, boolean hasApiKey, boolean configured) { }

    record ProviderConfig(String baseUrl, String model, String apiKey, boolean enabled) {
        boolean configured() {
            return enabled && !baseUrl.isBlank() && !model.isBlank() && !apiKey.isBlank();
        }

        URI completionsUri() {
            return URI.create(baseUrl + CHAT_PATH);
        }

        @Override
        public String toString() {
            return "ProviderConfig[configured=" + configured() + "]";
        }
    }
}
