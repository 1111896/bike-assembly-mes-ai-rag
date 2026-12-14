package com.bikeassembly.ai;

import com.bikeassembly.service.AiLocalChatClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiLocalChatClientTest {
    private HttpServer server;
    private AtomicReference<String> requestBody;
    private AiLocalChatClient client;

    @BeforeEach
    void setUp() throws Exception {
        requestBody = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            boolean stream = requestBody.get().contains("\"stream\":true");
            byte[] response = (stream
                    ? "data: {\"choices\":[{\"delta\":{\"content\":\"本地\"}}]}\n\n"
                        + "data: {\"choices\":[{\"delta\":{\"content\":\"回答\"}}]}\n\n"
                        + "data: [DONE]\n\n"
                    : "{\"choices\":[{\"message\":{\"content\":\"本地回答\"}}]}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", stream ? "text/event-stream" : "application/json");
            exchange.sendResponseHeaders(200, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();
        client = new AiLocalChatClient(new ObjectMapper(), true,
                "http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "local-test", "");
    }

    @AfterEach
    void tearDown() throws Exception {
        client.close();
        server.stop(0);
    }

    @Test
    void completeUsesConfiguredLocalModelAndOpenAiCompatiblePayload() throws Exception {
        assertEquals("本地回答", client.complete("system", "private question", 300));
        assertTrue(requestBody.get().contains("\"model\":\"local-test\""));
        assertTrue(requestBody.get().contains("\"reasoning_effort\":\"none\""));
        assertTrue(requestBody.get().contains("private question"));
    }

    @Test
    void streamEmitsOpenAiCompatibleDeltas() throws Exception {
        List<String> deltas = new ArrayList<>();

        client.stream("system", "private question", 300, deltas::add);

        assertEquals(List.of("本地", "回答"), deltas);
        assertTrue(requestBody.get().contains("\"stream\":true"));
    }

    @Test
    void publicEndpointsCannotBeUsedForPrivateChat() throws Exception {
        AiLocalChatClient unsafe = new AiLocalChatClient(new ObjectMapper(), true,
                "https://api.example.com/v1", "remote", "secret");
        try {
            assertFalse(unsafe.isConfigured());
            assertThrows(IllegalStateException.class,
                    () -> unsafe.complete("system", "private text", 100));
        } finally {
            unsafe.close();
        }
    }
}
