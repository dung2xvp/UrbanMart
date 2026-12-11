package com.haui.UrbanMart.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@Slf4j
public class AiCallLoggingAdvisor implements CallAdvisor {

    public static final String FEATURE_PARAM = "ai.feature";

    @Override
    public String getName() {
        return "AiCallLoggingAdvisor";
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public ChatClientResponse adviseCall(
            ChatClientRequest request,
            CallAdvisorChain chain
    ) {
        long startNanos = System.nanoTime();
        String feature = resolveFeature(request.context());
        try {
            ChatClientResponse response = chain.nextCall(request);
            long latencyMs = (System.nanoTime() - startNanos) / 1_000_000L;
            logCall(feature, response.chatResponse(), latencyMs, "ok", null);
            return response;
        } catch (RuntimeException exception) {
            long latencyMs = (System.nanoTime() - startNanos) / 1_000_000L;
            logCall(feature, null, latencyMs, "error", exception.getClass().getSimpleName());
            throw exception;
        }
    }

    static String formatLogLine(
            String feature,
            ChatResponse chatResponse,
            long latencyMs,
            String status,
            String errorType
    ) {
        String model = "unknown";
        Integer promptTokens = null;
        Integer completionTokens = null;
        if (chatResponse != null && chatResponse.getMetadata() != null) {
            ChatResponseMetadata metadata = chatResponse.getMetadata();
            if (metadata.getModel() != null && !metadata.getModel().isBlank()) {
                model = metadata.getModel();
            }
            Usage usage = metadata.getUsage();
            if (usage != null) {
                promptTokens = usage.getPromptTokens();
                completionTokens = usage.getCompletionTokens();
            }
        }
        StringBuilder line = new StringBuilder("AI call feature=").append(feature)
                .append(" model=").append(model)
                .append(" latencyMs=").append(latencyMs)
                .append(" status=").append(status);
        if (promptTokens != null || completionTokens != null) {
            line.append(" promptTokens=").append(promptTokens)
                    .append(" completionTokens=").append(completionTokens);
        }
        if (errorType != null) {
            line.append(" error=").append(errorType);
        }
        return line.toString();
    }

    private static String resolveFeature(Map<String, Object> context) {
        if (context == null) {
            return "unknown";
        }
        Object value = context.get(FEATURE_PARAM);
        return value instanceof String text && !text.isBlank() ? text : "unknown";
    }

    private void logCall(
            String feature,
            ChatResponse chatResponse,
            long latencyMs,
            String status,
            String errorType
    ) {
        String line = formatLogLine(feature, chatResponse, latencyMs, status, errorType);
        if ("error".equals(status)) {
            log.warn(line);
        } else {
            log.info(line);
        }
    }
}
