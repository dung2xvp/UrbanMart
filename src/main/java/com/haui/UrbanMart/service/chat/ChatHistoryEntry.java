package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.ChatResponseType;

public record ChatHistoryEntry(
        String sender,
        String text,
        ChatResponseType type
) {
}
