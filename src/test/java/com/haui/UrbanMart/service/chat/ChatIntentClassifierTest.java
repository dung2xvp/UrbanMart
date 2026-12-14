package com.haui.UrbanMart.service.chat;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ChatIntentClassifierTest {

    @Test
    void classifiesClearIntentGroupsDeterministicallyWithoutCallingModel() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        when(builder.build()).thenReturn(chatClient);
        ChatIntentClassifier classifier = new ChatIntentClassifier(builder);

        assertEquals(ChatIntent.RECIPE_SUGGESTION, classifier.classify("Cho tôi nguyên liệu làm món bò kho", List.of()));
        assertEquals(ChatIntent.HEALTH_ALLERGY, classifier.classify("Tôi bị dị ứng hải sản, gợi ý giúp món ăn an toàn", List.of()));
        assertEquals(ChatIntent.PRODUCT_COMPARISON, classifier.classify("Bia 1664 Blanc và Bia 333 khác nhau thế nào?", List.of()));
        assertEquals(ChatIntent.PRODUCT_DETAIL, classifier.classify("Thịt bò này xuất xứ từ Úc hay Việt Nam?", List.of()));
        assertEquals(ChatIntent.PROMOTION_VOUCHER, classifier.classify("Đơn hàng của mình đang 180k thì dùng được voucher nào?", List.of()));
        assertEquals(ChatIntent.ORDER_LOOKUP, classifier.classify("Đơn hàng gần nhất của mình đang giao tới đâu rồi?", List.of()));
        assertEquals(ChatIntent.ORDER_LOOKUP, classifier.classify("Kiểm tra UM-20261211-089", List.of()));
        assertEquals(ChatIntent.BRANCH_POLICY, classifier.classify("Chi nhánh này mở cửa đến mấy giờ tối?", List.of()));
        assertEquals(ChatIntent.BRANCH_POLICY, classifier.classify("Hàng giao bị dập nát thì đổi trả ra sao?", List.of()));
        assertEquals(ChatIntent.GENERAL, classifier.classify("Xin chào, bạn giúp được gì cho tôi?", List.of()));

        verifyNoInteractions(chatClient);
    }

    @Test
    void usesModelForAmbiguousMessages() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class, RETURNS_SELF);
        ChatClient.CallResponseSpec callSpec = mock(ChatClient.CallResponseSpec.class);
        when(builder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callSpec);
        when(callSpec.entity(ChatIntentClassifier.ModelIntent.class))
                .thenReturn(new ChatIntentClassifier.ModelIntent("PRODUCT_SEARCH"));

        ChatIntentClassifier classifier = new ChatIntentClassifier(builder);

        assertEquals(
                ChatIntent.PRODUCT_SEARCH,
                classifier.classify("Tìm giúp mình các loại bia dưới 25.000đ/lon", List.of())
        );
    }

    @Test
    void fallsBackToGeneralWhenModelThrowsOrReturnsInvalidIntent() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class, RETURNS_SELF);
        when(builder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.call()).thenThrow(new RuntimeException("timeout"));

        ChatIntentClassifier classifier = new ChatIntentClassifier(builder);

        assertEquals(ChatIntent.GENERAL, classifier.classify("Xin chào shop", List.of()));
    }
}
