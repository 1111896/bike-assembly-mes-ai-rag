package com.bikeassembly.service;

import com.bikeassembly.exception.BaseException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import com.bikeassembly.vo.FaceDetectionVO;

/**
 * 本地人脸服务适配器。协议故意收敛为特征提取 + 活体结果，
 * 后端不保存原始图像。
 */
@Component
public class FaceEmbeddingClient {
    private static final int MAX_IMAGE_BASE64_CHARS = 5_600_000;
    private final RestClient client;

    public FaceEmbeddingClient(
            @Value("${ai.face.service-url:${FACE_SERVICE_URL:http://localhost:8092}}") String serviceUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(2_000);
        requestFactory.setReadTimeout(8_000);
        this.client = RestClient.builder().baseUrl(serviceUrl)
                .requestFactory(requestFactory).build();
    }

    @SuppressWarnings("unchecked")
    public FaceResult extract(String imageBase64) {
        if (imageBase64 == null || imageBase64.isBlank()) {
            throw new BaseException("人脸图像不能为空");
        }
        if (imageBase64.length() > MAX_IMAGE_BASE64_CHARS) {
            throw new BaseException("人脸图像过大");
        }
        try {
            Map<String, Object> body = client.post()
                    .uri("/v1/face/embedding")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("imageBase64", imageBase64))
                    .retrieve()
                    .body(Map.class);
            if (body == null) throw new BaseException("人脸服务返回为空");
            int faceCount = ((Number) body.getOrDefault("faceCount", 0)).intValue();
            boolean liveness = Boolean.TRUE.equals(body.get("liveness"));
            List<Number> values = (List<Number>) body.get("embedding");
            if (faceCount != 1) throw new BaseException(faceCount == 0 ? "未检测到人脸" : "请确保画面中只有一张人脸");
            if (!liveness) throw new BaseException("活体检测未通过，请使用实时摄像头采集");
            if (values == null || values.size() != 128) throw new BaseException("人脸特征维度无效");
            double[] embedding = new double[values.size()];
            double norm = 0;
            for (int i = 0; i < values.size(); i++) {
                embedding[i] = values.get(i).doubleValue();
                if (!Double.isFinite(embedding[i])) throw new BaseException("人脸特征包含无效数值");
                norm += embedding[i] * embedding[i];
            }
            if (norm == 0) throw new BaseException("人脸特征无效");
            return new FaceResult(embedding, true);
        } catch (BaseException e) {
            throw e;
        } catch (Exception e) {
            throw new BaseException("本地人脸服务不可用，已拒绝人脸操作");
        }
    }

    @SuppressWarnings("unchecked")
    public FaceResult extractTemplate(String imageBase64) {
        Map<String, Object> body = post("/v1/face/template-embedding", Map.of("imageBase64", imageBase64));
        return parse(body, false);
    }

    @SuppressWarnings("unchecked")
    public FaceDetectionVO detect(String imageBase64) {
        Map<String, Object> body = post("/v1/face/detection", Map.of("imageBase64", imageBase64));
        List<Map<String, Number>> boxes = (List<Map<String, Number>>) body.getOrDefault("boxes", List.of());
        return new FaceDetectionVO(((Number) body.getOrDefault("faceCount", 0)).intValue(),
                boxes.stream().map(b -> new FaceDetectionVO.Box(b.get("x").doubleValue(), b.get("y").doubleValue(),
                        b.get("width").doubleValue(), b.get("height").doubleValue())).toList(),
                Boolean.TRUE.equals(body.get("quality")), String.valueOf(body.getOrDefault("code", "UNAVAILABLE")),
                String.valueOf(body.getOrDefault("message", "请重新采集")));
    }

    @SuppressWarnings("unchecked")
    public List<FaceResult> verifyFrames(List<String> frames) {
        Map<String, Object> body = post("/v1/face/frames", Map.of("frames", frames));
        if (!Boolean.TRUE.equals(body.get("passed"))) throw new BaseException(String.valueOf(body.getOrDefault("reason", "人脸活体检测未通过")));
        List<Map<String, Object>> results = (List<Map<String, Object>>) body.get("results");
        if (results == null || results.size() != 3) throw new BaseException("连续采集帧数无效");
        return results.stream().map(this::parse).toList();
    }

    private Map<String, Object> post(String path, Object request) {
        try {
            Map<?, ?> response = client.post().uri(path).contentType(MediaType.APPLICATION_JSON)
                    .body(request).retrieve().body(Map.class);
            if (response == null) throw new BaseException("人脸服务返回为空");
            return (Map<String, Object>) response;
        } catch (BaseException e) {
            throw e;
        } catch (Exception e) {
            throw new BaseException("本地人脸服务不可用，已拒绝人脸操作");
        }
    }

    @SuppressWarnings("unchecked")
    private FaceResult parse(Map<String, Object> body) {
        return parse(body, true);
    }

    @SuppressWarnings("unchecked")
    private FaceResult parse(Map<String, Object> body, boolean requireLiveness) {
        int count = ((Number) body.getOrDefault("faceCount", 0)).intValue();
        boolean live = Boolean.TRUE.equals(body.get("liveness"));
        List<Number> values = (List<Number>) body.get("embedding");
        if (count != 1) throw new BaseException(count == 0 ? "未检测到人脸" : "请确保画面中只有一张人脸");
        if (!Boolean.TRUE.equals(body.get("quality"))) throw new BaseException("照片过暗、模糊、人脸过小或姿态不合适，请重拍");
        if (requireLiveness && !live) throw new BaseException("活体检测未通过，请使用实时摄像头采集");
        if (values == null || values.size() != 128) throw new BaseException("人脸特征维度无效");
        double[] embedding = new double[values.size()];
        double norm = 0;
        for (int i = 0; i < values.size(); i++) {
            embedding[i] = values.get(i).doubleValue();
            if (!Double.isFinite(embedding[i])) throw new BaseException("人脸特征包含无效数值");
            norm += embedding[i] * embedding[i];
        }
        if (norm == 0) throw new BaseException("人脸特征无效");
        return new FaceResult(embedding, live);
    }

    public boolean isReady() {
        return health().ready();
    }

    public FaceHealth health() {
        try {
            Map<?, ?> health = client.get().uri("/health").retrieve().body(Map.class);
            if (health == null) return new FaceHealth(true, false, "人脸服务返回为空");
            boolean ready = Boolean.TRUE.equals(health.get("ready"));
            Object detail = health.get("detail");
            String message = detail == null ? (ready ? "人脸权重已加载" : "人脸权重未就绪") : String.valueOf(detail);
            return new FaceHealth(true, ready, message);
        } catch (org.springframework.web.client.RestClientResponseException e) {
            return new FaceHealth(true, false, "人脸服务已启动，但模型尚未加载或配置无效");
        } catch (Exception e) {
            return new FaceHealth(false, false, "人脸服务不可达");
        }
    }

    public record FaceResult(double[] embedding, boolean liveness) {
    }

    public record FaceHealth(boolean reachable, boolean ready, String message) {
    }
}
