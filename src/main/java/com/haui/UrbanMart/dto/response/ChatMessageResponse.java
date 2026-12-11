package com.haui.UrbanMart.dto.response;

import com.haui.UrbanMart.dto.ChatMode;
import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.entity.PromotionType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record ChatMessageResponse(
        String messageId,
        String sessionId,
        ChatMode mode,
        String sender,
        String senderName,
        ChatResponseType type,
        String replyText,
        List<SuggestedProduct> suggestedProducts,
        List<SuggestedRecipe> suggestedRecipes,
        ComparisonTable comparisonTable,
        List<SuggestedVoucher> suggestedVouchers,
        List<SuggestedOrder> suggestedOrders,
        List<String> quickReplies,
        OffsetDateTime timestamp
) {
    public ChatMessageResponse {
        suggestedProducts = suggestedProducts == null ? List.of() : List.copyOf(suggestedProducts);
        suggestedRecipes = suggestedRecipes == null ? List.of() : List.copyOf(suggestedRecipes);
        suggestedVouchers = suggestedVouchers == null ? List.of() : List.copyOf(suggestedVouchers);
        suggestedOrders = suggestedOrders == null ? List.of() : List.copyOf(suggestedOrders);
        quickReplies = quickReplies == null ? List.of() : List.copyOf(quickReplies);
    }

    public record SuggestedProduct(
            UUID id,
            String sku,
            String name,
            BigDecimal basePrice,
            BigDecimal displayPrice,
            String imageUrl,
            String unit,
            int availableQuantity,
            boolean inStock,
            String badgeText
    ) {
        public static String computeBadgeText(BigDecimal basePrice, BigDecimal displayPrice) {
            if (basePrice == null || displayPrice == null
                    || basePrice.compareTo(BigDecimal.ZERO) <= 0
                    || displayPrice.compareTo(basePrice) >= 0) {
                return null;
            }
            int percent = basePrice.subtract(displayPrice)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(basePrice, 0, RoundingMode.HALF_UP)
                    .intValue();
            return percent > 0 ? "Giảm " + percent + "%" : null;
        }
    }

    public record SuggestedRecipe(
            UUID recipeId,
            String name,
            String category,
            String description,
            String imageUrl,
            String reason,
            List<SuggestedRecipeIngredient> ingredients
    ) {
        public SuggestedRecipe {
            ingredients = ingredients == null ? List.of() : List.copyOf(ingredients);
        }
    }

    public record SuggestedRecipeIngredient(
            UUID productId,
            String productName,
            String imageUrl,
            BigDecimal price,
            String unit,
            int quantity,
            boolean isRequired,
            boolean activeProduct
    ) {
    }

    public record ComparisonTable(
            List<String> headers,
            List<List<String>> rows
    ) {
        public ComparisonTable {
            headers = headers == null ? List.of() : List.copyOf(headers);
            rows = rows == null
                    ? List.of()
                    : rows.stream().map(row -> row == null ? List.<String>of() : List.copyOf(row)).toList();
        }
    }

    public record SuggestedVoucher(
            UUID id,
            String code,
            String title,
            PromotionType discountType,
            BigDecimal discountValue,
            BigDecimal maxDiscountAmount,
            BigDecimal minOrderAmount,
            OffsetDateTime endDate,
            boolean canApply,
            BigDecimal amountToMinOrder,
            Set<UUID> applicableCategoryIds
    ) {
        public SuggestedVoucher {
            applicableCategoryIds = applicableCategoryIds == null
                    ? Set.of()
                    : Set.copyOf(applicableCategoryIds);
        }
    }

    public record SuggestedOrder(
            UUID orderId,
            String orderCode,
            String status,
            String statusLabel,
            BigDecimal totalAmount,
            int itemCount,
            String estimatedDelivery,
            OffsetDateTime createdAt
    ) {
    }
}
