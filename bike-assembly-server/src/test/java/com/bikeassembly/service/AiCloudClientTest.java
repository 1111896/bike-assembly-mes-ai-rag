package com.bikeassembly.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class AiCloudClientTest {
    @Test
    void outputTokenBudgetHonorsConfiguredLimitAndHardCeiling() throws Exception {
        AiCloudClient client = new AiCloudClient(new ObjectMapper(), mock(AiLlmSettingsService.class));
        try {
            ReflectionTestUtils.setField(client, "configuredMaxTokens", 120);
            assertEquals(120, boundedTokens(client, 1200));
            assertEquals(50, boundedTokens(client, 50));
            assertEquals(1, boundedTokens(client, 0));

            ReflectionTestUtils.setField(client, "configuredMaxTokens", 5000);
            assertEquals(4096, boundedTokens(client, 5000));
        } finally {
            client.close();
        }
    }

    private static int boundedTokens(AiCloudClient client, int requested) {
        return (Integer) ReflectionTestUtils.invokeMethod(client, "boundedTokens", requested);
    }
}
