package com.haui.UrbanMart.config;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.haui.UrbanMart.service.AiCallLoggingAdvisor;
import org.springframework.ai.chat.client.ChatClientCustomizer;
import org.springframework.ai.google.genai.embedding.GoogleGenAiEmbeddingConnectionDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Configuration
public class GeminiConfig {

    @Bean
    public Client googleGenAiClient(
            @Value("${spring.ai.google.genai.api-key:}") String apiKey,
            @Value("${app.ai.timeout-ms:15000}") int timeoutMs
    ) {
        Client.Builder builder = Client.builder()
                .httpOptions(buildHttpOptions(timeoutMs));
        if (StringUtils.hasText(apiKey)) {
            builder.apiKey(apiKey);
        }
        return builder.build();
    }

    @Bean
    public GoogleGenAiEmbeddingConnectionDetails googleGenAiEmbeddingConnectionDetails(
            Client googleGenAiClient
    ) {
        return GoogleGenAiEmbeddingConnectionDetails.builder()
                .genAiClient(googleGenAiClient)
                .build();
    }

    @Bean
    public ChatClientCustomizer aiCallLoggingChatClientCustomizer(
            AiCallLoggingAdvisor advisor
    ) {
        return builder -> builder.defaultAdvisors(advisor);
    }

    static HttpOptions buildHttpOptions(int timeoutMs) {
        if (timeoutMs <= 0) {
            throw new IllegalArgumentException("app.ai.timeout-ms phải lớn hơn 0");
        }
        return HttpOptions.builder()
                .timeout(timeoutMs)
                .build();
    }
}
