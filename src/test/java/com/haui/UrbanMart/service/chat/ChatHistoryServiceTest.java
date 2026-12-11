package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.ChatMode;
import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.response.ChatMessageResponse;
import com.haui.UrbanMart.entity.ChatMessage;
import com.haui.UrbanMart.entity.ChatSession;
import com.haui.UrbanMart.repository.ChatMessageRepository;
import com.haui.UrbanMart.repository.ChatSessionRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatHistoryServiceTest {

    @Test
    void recordTurnCreatesSessionAndPersistsUserAndBotMessagesWithRichCards() {
        ChatSessionRepository sessionRepo = mock(ChatSessionRepository.class);
        ChatMessageRepository messageRepo = mock(ChatMessageRepository.class);
        ChatHistoryService service = new ChatHistoryService(sessionRepo, messageRepo);

        UUID customerId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 11, 16, 0, 0, 0, ZoneOffset.UTC);

        when(sessionRepo.findById("sess-1")).thenReturn(Optional.empty());

        ChatMessageResponse botResponse = new ChatMessageResponse(
                UUID.randomUUID().toString(),
                "sess-1",
                ChatMode.AI,
                "BOT",
                "Trợ lý AI UrbanMart",
                ChatResponseType.PRODUCT_LIST,
                "Dưới đây là các loại bia dưới 25k",
                List.of(new ChatMessageResponse.SuggestedProduct(
                        productId, "BIA-333", "Bia 333",
                        BigDecimal.valueOf(15000), BigDecimal.valueOf(13500),
                        null, "Lon", 20, true, "Giảm 10%"
                )),
                List.of(),
                null,
                List.of(),
                List.of(),
                List.of("Xem thêm bia"),
                now
        );

        service.recordTurn(customerId, branchId, "sess-1", "Tìm bia\n dưới 25k", botResponse);

        ArgumentCaptor<ChatSession> sessionCaptor = ArgumentCaptor.forClass(ChatSession.class);
        verify(sessionRepo).save(sessionCaptor.capture());
        assertEquals("Tìm bia dưới 25k", sessionCaptor.getValue().getTitle());
        assertEquals(customerId, sessionCaptor.getValue().getCustomerId());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ChatMessage>> messagesCaptor = ArgumentCaptor.forClass(List.class);
        verify(messageRepo).saveAll(messagesCaptor.capture());
        List<ChatMessage> saved = messagesCaptor.getValue();
        assertEquals(2, saved.size());
        assertEquals("USER", saved.get(0).getSender());
        assertEquals("BOT", saved.get(1).getSender());
        assertTrue(saved.get(0).getCreatedAt().isBefore(saved.get(1).getCreatedAt()));
        assertEquals(1, saved.get(1).getPayloadJson().suggestedProducts().size());
        assertEquals("Giảm 10%", saved.get(1).getPayloadJson().suggestedProducts().get(0).badgeText());
    }

    @Test
    void rejectsAccessToAnotherCustomersSession() {
        ChatSessionRepository sessionRepo = mock(ChatSessionRepository.class);
        ChatMessageRepository messageRepo = mock(ChatMessageRepository.class);
        ChatHistoryService service = new ChatHistoryService(sessionRepo, messageRepo);

        UUID ownerId = UUID.randomUUID();
        UUID otherCustomerId = UUID.randomUUID();
        ChatSession session = new ChatSession();
        session.setSessionId("sess-owner");
        session.setCustomerId(ownerId);
        when(sessionRepo.findById("sess-owner")).thenReturn(Optional.of(session));

        assertThrows(AccessDeniedException.class, () -> service.loadRecent(otherCustomerId, "sess-owner", 6));
        assertThrows(AccessDeniedException.class, () -> service.getSessionMessages(otherCustomerId, "sess-owner"));
    }

    @Test
    void getSessionMessagesReturnsEmptyListForNewSession() {
        ChatSessionRepository sessionRepo = mock(ChatSessionRepository.class);
        ChatMessageRepository messageRepo = mock(ChatMessageRepository.class);
        ChatHistoryService service = new ChatHistoryService(sessionRepo, messageRepo);

        when(sessionRepo.findById("brand-new")).thenReturn(Optional.empty());

        assertTrue(service.getSessionMessages(UUID.randomUUID(), "brand-new").isEmpty());
    }

    @Test
    void loadRecentReturnsMessagesInChronologicalOrder() {
        ChatSessionRepository sessionRepo = mock(ChatSessionRepository.class);
        ChatMessageRepository messageRepo = mock(ChatMessageRepository.class);
        ChatHistoryService service = new ChatHistoryService(sessionRepo, messageRepo);

        UUID customerId = UUID.randomUUID();
        ChatSession session = new ChatSession();
        session.setSessionId("sess-1");
        session.setCustomerId(customerId);
        when(sessionRepo.findById("sess-1")).thenReturn(Optional.of(session));

        ChatMessage newer = new ChatMessage();
        newer.setSender("BOT");
        newer.setReplyText("Câu trả lời");
        newer.setType(ChatResponseType.TEXT);

        ChatMessage older = new ChatMessage();
        older.setSender("USER");
        older.setReplyText("Câu hỏi");
        older.setType(ChatResponseType.TEXT);

        when(messageRepo.findBySessionIdOrderByCreatedAtDesc(eq("sess-1"), any()))
                .thenReturn(List.of(newer, older));

        List<ChatHistoryEntry> entries = service.loadRecent(customerId, "sess-1", 6);
        assertEquals(2, entries.size());
        assertEquals("USER", entries.get(0).sender());
        assertEquals("BOT", entries.get(1).sender());
    }
}
