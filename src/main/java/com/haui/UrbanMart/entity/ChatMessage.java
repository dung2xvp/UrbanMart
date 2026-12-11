package com.haui.UrbanMart.entity;

import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.response.ChatMessageResponse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "chat_messages")
@Getter
@Setter
public class ChatMessage {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "session_id", nullable = false, updatable = false, length = 100)
    private String sessionId;

    @Column(nullable = false, length = 10)
    private String sender;

    @Column(name = "sender_name", nullable = false, length = 100)
    private String senderName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ChatResponseType type;

    @Column(name = "reply_text", nullable = false, columnDefinition = "TEXT")
    private String replyText;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload_json", columnDefinition = "jsonb")
    private Payload payloadJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public record Payload(
            List<ChatMessageResponse.SuggestedProduct> suggestedProducts,
            List<ChatMessageResponse.SuggestedRecipe> suggestedRecipes,
            ChatMessageResponse.ComparisonTable comparisonTable,
            List<ChatMessageResponse.SuggestedVoucher> suggestedVouchers,
            List<ChatMessageResponse.SuggestedOrder> suggestedOrders,
            List<String> quickReplies
    ) {
    }
}
