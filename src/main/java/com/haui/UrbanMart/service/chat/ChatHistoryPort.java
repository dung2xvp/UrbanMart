package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.response.ChatMessageResponse;

import java.util.List;
import java.util.UUID;

public interface ChatHistoryPort {

    List<ChatHistoryEntry> loadRecent(UUID customerId, String sessionId, int limit);

    void recordTurn(
            UUID customerId,
            UUID branchId,
            String sessionId,
            String userMessage,
            ChatMessageResponse botResponse
    );
}
