package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.response.ChatMessageResponse;

import java.util.List;

public record ChatTurnResult(
        ChatResponseType type,
        String replyText,
        List<ChatMessageResponse.SuggestedProduct> suggestedProducts,
        List<ChatMessageResponse.SuggestedRecipe> suggestedRecipes,
        ChatMessageResponse.ComparisonTable comparisonTable,
        List<ChatMessageResponse.SuggestedVoucher> suggestedVouchers,
        List<ChatMessageResponse.SuggestedOrder> suggestedOrders,
        List<String> quickReplies
) {
    public ChatTurnResult {
        suggestedProducts = suggestedProducts == null ? List.of() : List.copyOf(suggestedProducts);
        suggestedRecipes = suggestedRecipes == null ? List.of() : List.copyOf(suggestedRecipes);
        suggestedVouchers = suggestedVouchers == null ? List.of() : List.copyOf(suggestedVouchers);
        suggestedOrders = suggestedOrders == null ? List.of() : List.copyOf(suggestedOrders);
        quickReplies = quickReplies == null ? List.of() : List.copyOf(quickReplies);
    }
}
