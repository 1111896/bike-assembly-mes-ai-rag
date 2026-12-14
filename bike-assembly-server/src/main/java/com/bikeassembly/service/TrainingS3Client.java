package com.bikeassembly.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;
import java.util.HexFormat;
import java.util.Locale;

/** Minimal path-style AWS Signature V4 client for a private MinIO bucket. */
@Component
@ConditionalOnProperty(prefix = "training.object-storage", name = "enabled", havingValue = "true")
public class TrainingS3Client {
    private static final DateTimeFormatter AMZ_DATE = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'", Locale.ROOT).withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.ROOT).withZone(ZoneOffset.UTC);
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).build();
    private final URI endpoint;
    private final String accessKey;
    private final String secretKey;
    private final String bucket;

    public TrainingS3Client(@Value("${training.object-storage.endpoint}") String endpoint,
            @Value("${training.object-storage.access-key}") String accessKey,
            @Value("${training.object-storage.secret-key}") String secretKey,
            @Value("${training.object-storage.bucket}") String bucket) {
        this.endpoint = URI.create(endpoint.replaceAll("/+$", ""));
        this.accessKey = accessKey;
        this.secretKey = secretKey;
        this.bucket = bucket;
    }

    public void ensureBucket() throws Exception {
        HttpResponse<byte[]> response = send("HEAD", null, "", "application/xml");
        if (response.statusCode() == 404) {
            HttpResponse<byte[]> created = send("PUT", new byte[0], "", "application/xml");
            if (created.statusCode() < 200 || created.statusCode() >= 300)
                throw failure("create bucket", created);
        } else if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw failure("check bucket", response);
        }
    }

    @org.springframework.context.annotation.Bean
    public org.springframework.boot.CommandLineRunner ensureTrainingBucket() {
        return args -> {
            Exception last = null;
            for (int attempt = 1; attempt <= 30; attempt++) {
                try {
                    ensureBucket();
                    return;
                } catch (Exception e) {
                    last = e;
                    if (attempt < 30) TimeUnit.SECONDS.sleep(2);
                }
            }
            throw new IllegalStateException("MinIO 桶初始化失败，已重试 30 次", last);
        };
    }

    public void put(String key, byte[] content, String contentType) throws Exception {
        HttpResponse<byte[]> response = send("PUT", content, key, contentType);
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw failure("put object", response);
    }

    public byte[] get(String key) throws Exception {
        HttpResponse<byte[]> response = send("GET", null, key, "application/octet-stream");
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw failure("get object", response);
        return response.body();
    }

    public void delete(String key) throws Exception {
        HttpResponse<byte[]> response = send("DELETE", null, key, "application/octet-stream");
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw failure("delete object", response);
    }

    private HttpResponse<byte[]> send(String method, byte[] body, String objectKey, String contentType) throws Exception {
        String path = "/" + encodePath(bucket) + (objectKey.isEmpty() ? "" : "/" + encodePath(objectKey));
        URI uri = URI.create(endpoint.getScheme() + "://" + endpoint.getRawAuthority() + path);
        String host = endpoint.getRawAuthority();
        String timestamp = AMZ_DATE.format(LocalDateTime.now(ZoneOffset.UTC).toInstant(ZoneOffset.UTC));
        String date = SHORT_DATE.format(LocalDate.now(ZoneOffset.UTC));
        String payloadHash = sha256(body == null ? new byte[0] : body);
        String canonicalHeaders = "host:" + host.toLowerCase(Locale.ROOT) + "\n"
                + "x-amz-content-sha256:" + payloadHash + "\n"
                + "x-amz-date:" + timestamp + "\n";
        String signedHeaders = "host;x-amz-content-sha256;x-amz-date";
        // SigV4 separates CanonicalHeaders from SignedHeaders with a blank line;
        // canonicalHeaders already ends with the required line terminator.
        String canonicalRequest = method + "\n" + path + "\n\n" + canonicalHeaders + "\n" + signedHeaders + "\n" + payloadHash;
        String scope = date + "/us-east-1/s3/aws4_request";
        String stringToSign = "AWS4-HMAC-SHA256\n" + timestamp + "\n" + scope + "\n" + sha256(canonicalRequest.getBytes(StandardCharsets.UTF_8));
        byte[] signingKey = hmac(hmac(hmac(hmac(("AWS4" + secretKey).getBytes(StandardCharsets.UTF_8), date), "us-east-1"), "s3"), "aws4_request");
        String signature = HexFormat.of().formatHex(hmac(signingKey, stringToSign));
        String authorization = "AWS4-HMAC-SHA256 Credential=" + accessKey + "/" + scope
                + ", SignedHeaders=" + signedHeaders + ", Signature=" + signature;
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri).timeout(java.time.Duration.ofSeconds(30))
                .header("x-amz-date", timestamp)
                .header("x-amz-content-sha256", payloadHash)
                .header("Authorization", authorization);
        if ("PUT".equals(method)) builder.header("Content-Type", contentType);
        if (body != null) builder.method(method, HttpRequest.BodyPublishers.ofByteArray(body));
        else builder.method(method, HttpRequest.BodyPublishers.noBody());
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private static String encodePath(String value) {
        StringBuilder output = new StringBuilder();
        for (String segment : value.split("/", -1)) {
            if (output.length() > 0) output.append('/');
            output.append(URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20").replace("%7E", "~"));
        }
        return output.toString();
    }

    private static String sha256(byte[] value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
    }

    private static byte[] hmac(byte[] key, String value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
    }

    private static Exception failure(String operation, HttpResponse<byte[]> response) {
        String detail = new String(response.body(), StandardCharsets.UTF_8);
        return new IllegalStateException("S3 " + operation + " failed: HTTP " + response.statusCode() + " " + detail);
    }
}
