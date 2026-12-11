package com.haui.UrbanMart.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiCallLoggingAdvisorTest {

    @Test
    void formatLogLineIncludesMetadataAndExcludesPromptContent() {
        ChatResponseMetadata metadata = ChatResponseMetadata.builder()
                .model("gemini-3.5-flash-lite")
                .usage(new DefaultUsage(120, 45))
                .build();
        ChatResponse response = new ChatResponse(
                List.of(new Generation(new AssistantMessage("secret user reply"))),
                metadata
        );

        String line = AiCallLoggingAdvisor.formatLogLine("chat", response, 230L, "ok", null);

        assertTrue(line.contains("feature=chat"));
        assertTrue(line.contains("model=gemini-3.5-flash-lite"));
        assertTrue(line.contains("latencyMs=230"));
        assertTrue(line.contains("promptTokens=120"));
        assertTrue(line.contains("completionTokens=45"));
        assertTrue(line.contains("status=ok"));
        assertFalse(line.contains("secret"));
    }

    @Test
    void advisorExecutesWithChatClientAndPropagatesErrors() {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        ChatResponseMetadata metadata = ChatResponseMetadata.builder()
                .model("gemini-3.5-flash-lite")
                .usage(new DefaultUsage(10, 5))
                .build();
        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(new Generation(new AssistantMessage("ok"))), metadata)
        );
        AiCallLoggingAdvisor advisor = new AiCallLoggingAdvisor();
        ChatClient client = ChatClient.builder(chatModel)
                .defaultAdvisors(advisor)
                .build();

        String content = client.prompt()
                .advisors(spec -> spec.param(AiCallLoggingAdvisor.FEATURE_PARAM, "recipe"))
                .user("canh chua")
                .call()
                .content();
        assertEquals("ok", content);

        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("timeout"));
        assertThrows(RuntimeException.class, () -> client.prompt()
                .advisors(spec -> spec.param(AiCallLoggingAdvisor.FEATURE_PARAM, "restock"))
                .user("rank")
                .call()
                .content());
    }
}
