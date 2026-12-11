package com.haui.UrbanMart.service.chat;

import java.util.Set;

public interface ChatIntentHandler {

    Set<ChatIntent> supportedIntents();

    ChatTurnResult handle(ChatIntentContext context);
}
