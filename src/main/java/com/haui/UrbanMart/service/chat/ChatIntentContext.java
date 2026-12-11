package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.request.ChatRequest;

import java.util.List;
import java.util.UUID;

public record ChatIntentContext(
        UUID customerId,
        ChatRequest request,
        ChatIntent intent,
        List<ChatHistoryEntry> recentHistory
) {
    public ChatIntentContext {
        recentHistory = recentHistory == null ? List.of() : List.copyOf(recentHistory);
    }
}
