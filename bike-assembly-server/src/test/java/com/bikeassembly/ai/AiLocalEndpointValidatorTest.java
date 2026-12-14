package com.bikeassembly.ai;

import com.bikeassembly.config.AiLocalEndpointValidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AiLocalEndpointValidatorTest {
    @Test
    void acceptsOnlyLocalPlainHttpEndpoints() {
        assertDoesNotThrow(() -> AiLocalEndpointValidator.requireLocal("http://localhost:11434/v1"));
        assertDoesNotThrow(() -> AiLocalEndpointValidator.requireLocal("http://host.docker.internal:11434/v1"));
        assertThrows(IllegalStateException.class,
                () -> AiLocalEndpointValidator.requireLocal("https://api.example.com/v1"));
        assertThrows(IllegalStateException.class,
                () -> AiLocalEndpointValidator.requireLocal("http://192.168.1.20:11434/v1"));
    }
}
