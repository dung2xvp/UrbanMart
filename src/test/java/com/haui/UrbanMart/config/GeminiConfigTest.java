package com.haui.UrbanMart.config;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import org.junit.jupiter.api.Test;
import org.springframework.ai.google.genai.embedding.GoogleGenAiEmbeddingConnectionDetails;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GeminiConfigTest {

    private final GeminiConfig config = new GeminiConfig();

    @Test
    void buildHttpOptionsSetsConfiguredTimeoutInMilliseconds() {
        HttpOptions options = GeminiConfig.buildHttpOptions(15000);

        assertEquals(15000, options.timeout().orElseThrow());
    }

    @Test
    void buildHttpOptionsRejectsNonPositiveTimeout() {
        assertThrows(IllegalArgumentException.class, () -> GeminiConfig.buildHttpOptions(0));
        assertThrows(IllegalArgumentException.class, () -> GeminiConfig.buildHttpOptions(-100));
    }

    @Test
    void embeddingConnectionDetailsSharesConfiguredGenAiClient() {
        Client client = config.googleGenAiClient("test-key", 15000);
        GoogleGenAiEmbeddingConnectionDetails details =
                config.googleGenAiEmbeddingConnectionDetails(client);

        assertNotNull(client);
        assertSame(client, details.getGenAiClient());
    }
}
