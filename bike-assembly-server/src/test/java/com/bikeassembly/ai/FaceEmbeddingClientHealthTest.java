package com.bikeassembly.ai;

import com.bikeassembly.service.FaceEmbeddingClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class FaceEmbeddingClientHealthTest {
    private HttpServer server;

    @AfterEach void stop() { if (server != null) server.stop(0); }

    private FaceEmbeddingClient client(int status, String body) throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/health", exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (var output = exchange.getResponseBody()) { output.write(bytes); }
        });
        server.start();
        return new FaceEmbeddingClient("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @Test void loadedModelsAreReachableAndReady() throws Exception {
        var health = client(200, "{\"ready\":true}").health();
        assertTrue(health.reachable()); assertTrue(health.ready());
    }

    @Test void http503MeansReachableButModelsUnavailable() throws Exception {
        var health = client(503, "{\"detail\":\"unloaded\"}").health();
        assertTrue(health.reachable()); assertFalse(health.ready());
        assertTrue(health.message().contains("模型"));
    }

    @Test void stoppedServiceIsUnreachable() throws Exception {
        var client = client(200, "{\"ready\":true}");
        server.stop(0);
        var health = client.health();
        assertFalse(health.reachable()); assertFalse(health.ready());
        assertEquals("人脸服务不可达", health.message());
    }
}
