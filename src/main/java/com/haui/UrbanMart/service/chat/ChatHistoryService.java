package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.ChatMode;
import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.response.ChatMessageResponse;
import com.haui.UrbanMart.dto.response.ChatSessionSummaryResponse;
import com.haui.UrbanMart.entity.ChatMessage;
import com.haui.UrbanMart.entity.ChatSession;
import com.haui.UrbanMart.repository.ChatMessageRepository;
import com.haui.UrbanMart.repository.ChatSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ChatHistoryService implements ChatHistoryPort {

    private static final int MAX_SESSIONS_RETURNED = 50;
    private static final int MAX_MESSAGES_RETURNED = 100;
    private static final int MAX_TITLE_LENGTH = 100;

    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ChatHistoryEntry> loadRecent(UUID customerId, String sessionId, int limit) {
        if (limit < 1) {
            return List.of();
        }
        Optional<ChatSession> session = sessionRepository.findById(sessionId);
        if (session.isEmpty()) {
            return List.of();
        }
        assertOwnership(session.get(), customerId);

        List<ChatMessage> recentDesc = messageRepository.findBySessionIdOrderByCreatedAtDesc(
                sessionId,
                PageRequest.of(0, limit)
        );
        List<ChatMessage> chronological = new ArrayList<>(recentDesc);
        Collections.reverse(chronological);
        return chronological.stream()
                .map(msg -> new ChatHistoryEntry(msg.getSender(), msg.getReplyText(), msg.getType()))
                .toList();
    }

    @Override
    @Transactional
    public void recordTurn(
            UUID customerId,
            UUID branchId,
            String sessionId,
            String userMessage,
            ChatMessageResponse botResponse
    ) {
        OffsetDateTime botTime = botResponse.timestamp() != null
                ? botResponse.timestamp()
                : OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime userTime = botTime.minusNanos(1_000_000);

        ChatSession session = sessionRepository.findById(sessionId).orElse(null);
        if (session == null) {
            session = new ChatSession();
            session.setSessionId(sessionId);
            session.setCustomerId(customerId);
            session.setBranchId(branchId);
            session.setTitle(buildTitle(userMessage));
            session.setCreatedAt(userTime);
            session.setUpdatedAt(botTime);
        } else {
            assertOwnership(session, customerId);
            session.setBranchId(branchId);
            session.setUpdatedAt(botTime);
        }
        sessionRepository.save(session);

        ChatMessage userEntry = new ChatMessage();
        userEntry.setId(UUID.randomUUID());
        userEntry.setSessionId(sessionId);
        userEntry.setSender("USER");
        userEntry.setSenderName("Bạn");
        userEntry.setType(ChatResponseType.TEXT);
        userEntry.setReplyText(userMessage);
        userEntry.setPayloadJson(null);
        userEntry.setCreatedAt(userTime);

        ChatMessage botEntry = new ChatMessage();
        botEntry.setId(parseMessageId(botResponse.messageId()));
        botEntry.setSessionId(sessionId);
        botEntry.setSender(botResponse.sender());
        botEntry.setSenderName(botResponse.senderName());
        botEntry.setType(botResponse.type());
        botEntry.setReplyText(botResponse.replyText());
        botEntry.setPayloadJson(new ChatMessage.Payload(
                botResponse.suggestedProducts(),
                botResponse.suggestedRecipes(),
                botResponse.comparisonTable(),
                botResponse.suggestedVouchers(),
                botResponse.suggestedOrders(),
                botResponse.quickReplies()
        ));
        botEntry.setCreatedAt(botTime);

        messageRepository.saveAll(List.of(userEntry, botEntry));
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getSessionMessages(UUID customerId, String sessionId) {
        Optional<ChatSession> session = sessionRepository.findById(sessionId);
        if (session.isEmpty()) {
            return List.of();
        }
        assertOwnership(session.get(), customerId);

        List<ChatMessage> recentDesc = messageRepository.findBySessionIdOrderByCreatedAtDesc(
                sessionId,
                PageRequest.of(0, MAX_MESSAGES_RETURNED)
        );
        List<ChatMessage> chronological = new ArrayList<>(recentDesc);
        Collections.reverse(chronological);
        return chronological.stream()
                .map(ChatHistoryService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChatSessionSummaryResponse> listSessions(UUID customerId) {
        return sessionRepository.findByCustomerIdOrderByUpdatedAtDesc(
                        customerId,
                        PageRequest.of(0, MAX_SESSIONS_RETURNED)
                ).stream()
                .map(session -> new ChatSessionSummaryResponse(
                        session.getSessionId(),
                        session.getBranchId(),
                        session.getTitle(),
                        session.getCreatedAt(),
                        session.getUpdatedAt()
                ))
                .toList();
    }

    static String buildTitle(String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            return "Cuộc trò chuyện mới";
        }
        String collapsed = userMessage.replaceAll("\\s+", " ").trim();
        return collapsed.length() <= MAX_TITLE_LENGTH
                ? collapsed
                : collapsed.substring(0, MAX_TITLE_LENGTH);
    }

    private static void assertOwnership(ChatSession session, UUID customerId) {
        if (!session.getCustomerId().equals(customerId)) {
            throw new AccessDeniedException("Bạn không có quyền truy cập phiên chat này");
        }
    }

    private static UUID parseMessageId(String messageId) {
        try {
            return UUID.fromString(messageId);
        } catch (RuntimeException ignored) {
            return UUID.randomUUID();
        }
    }

    private static ChatMessageResponse toResponse(ChatMessage msg) {
        ChatMessage.Payload payload = msg.getPayloadJson();
        return new ChatMessageResponse(
                msg.getId().toString(),
                msg.getSessionId(),
                ChatMode.AI,
                msg.getSender(),
                msg.getSenderName(),
                msg.getType(),
                msg.getReplyText(),
                payload == null ? List.of() : payload.suggestedProducts(),
                payload == null ? List.of() : payload.suggestedRecipes(),
                payload == null ? null : payload.comparisonTable(),
                payload == null ? List.of() : payload.suggestedVouchers(),
                payload == null ? List.of() : payload.suggestedOrders(),
                payload == null ? List.of() : payload.quickReplies(),
                msg.getCreatedAt()
        );
    }
}
