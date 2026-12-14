package com.bikeassembly.reporting;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.Set;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.web.client.RestClientException;
import java.io.UncheckedIOException;

@RestController
public class DashboardReportController {
    private static final Set<String> FORWARDED_RESPONSE_HEADERS = Set.of(
            HttpHeaders.CONTENT_TYPE.toLowerCase(), "cache-control", "x-request-id", "x-response-time-ms");
    private static final Set<String> HOP_BY_HOP_HEADERS = Set.of(
            "host", "connection", "content-length", "transfer-encoding", "upgrade");
    private final RestClient client;
    private final List<String> coreBaseUrls;
    private final AtomicInteger nextCore = new AtomicInteger();

    public DashboardReportController(RestClient.Builder builder,
            @Value("${reporting.core-base-urls:http://backend-a:8080,http://backend-b:8080}") String coreBaseUrls) {
        this.client = builder.build();
        this.coreBaseUrls = Arrays.stream(coreBaseUrls.split(","))
                .map(String::trim).filter(value -> !value.isEmpty()).map(value -> value.replaceAll("/+$", "")).toList();
        if (this.coreBaseUrls.isEmpty()) {
            throw new IllegalArgumentException("reporting.core-base-urls must contain at least one MES node");
        }
    }

    @GetMapping("/admin/dashboard/screen")
    public ResponseEntity<byte[]> screen(HttpServletRequest request,
                                         @RequestHeader HttpHeaders incomingHeaders) {
        String query = request.getQueryString();
        int start = Math.floorMod(nextCore.getAndIncrement(), coreBaseUrls.size());
        ProxyResponse upstream = null;
        for (int attempt = 0; attempt < coreBaseUrls.size(); attempt++) {
            String baseUrl = coreBaseUrls.get((start + attempt) % coreBaseUrls.size());
            URI target = URI.create(baseUrl + "/admin/dashboard/screen" + (query == null ? "" : "?" + query));
            try {
                upstream = client.method(HttpMethod.GET).uri(target)
                        .headers(headers -> incomingHeaders.forEach((name, values) -> {
                            if (!HOP_BY_HOP_HEADERS.contains(name.toLowerCase())) values.forEach(value -> headers.add(name, value));
                        }))
                        .exchange((outgoing, response) -> new ProxyResponse(response.getStatusCode(),
                                response.getHeaders(), readBody(response)));
                if (!upstream.status.is5xxServerError() || attempt == coreBaseUrls.size() - 1) break;
            } catch (RestClientException e) {
                if (attempt == coreBaseUrls.size() - 1) {
                    return ResponseEntity.status(503).contentType(MediaType.APPLICATION_JSON)
                            .body("{\"code\":0,\"msg\":\"报表服务暂时不可用\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
            } catch (UncheckedIOException e) {
                if (attempt == coreBaseUrls.size() - 1) {
                    return ResponseEntity.status(503).contentType(MediaType.APPLICATION_JSON)
                            .body("{\"code\":0,\"msg\":\"报表服务暂时不可用\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
            }
        }

        HttpHeaders responseHeaders = new HttpHeaders();
        upstream.headers.forEach((name, values) -> {
            if (FORWARDED_RESPONSE_HEADERS.contains(name.toLowerCase())) values.forEach(value -> responseHeaders.add(name, value));
        });
        if (!responseHeaders.containsKey(HttpHeaders.CONTENT_TYPE)) {
            responseHeaders.setContentType(MediaType.APPLICATION_JSON);
        }
        return new ResponseEntity<>(upstream.body, responseHeaders, upstream.status);
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("ok");
    }

    private record ProxyResponse(HttpStatusCode status, HttpHeaders headers, byte[] body) { }

    private static byte[] readBody(org.springframework.http.client.ClientHttpResponse response) {
        try { return response.getBody().readAllBytes(); }
        catch (java.io.IOException e) { throw new UncheckedIOException(e); }
    }
}
