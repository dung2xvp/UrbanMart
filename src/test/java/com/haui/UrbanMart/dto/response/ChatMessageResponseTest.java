package com.haui.UrbanMart.dto.response;

import com.haui.UrbanMart.dto.ChatMode;
import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.entity.PromotionType;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatMessageResponseTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void nullCollectionsDefaultToEmptyLists() {
        ChatMessageResponse response = new ChatMessageResponse(
                "msg-1",
                "sess-1",
                ChatMode.AI,
                "BOT",
                "Trợ lý AI UrbanMart",
                ChatResponseType.TEXT,
                "Xin chào",
                null,
                null,
                null,
                null,
                null,
                null,
                OffsetDateTime.of(2026, 12, 11, 16, 0, 0, 0, ZoneOffset.UTC)
        );

        assertTrue(response.suggestedProducts().isEmpty());
        assertTrue(response.suggestedRecipes().isEmpty());
        assertNull(response.comparisonTable());
        assertTrue(response.suggestedVouchers().isEmpty());
        assertTrue(response.suggestedOrders().isEmpty());
        assertTrue(response.quickReplies().isEmpty());
    }

    @Test
    void computesDiscountBadgeTextAccurately() {
        assertEquals(
                "Giảm 10%",
                ChatMessageResponse.SuggestedProduct.computeBadgeText(
                        BigDecimal.valueOf(15000),
                        BigDecimal.valueOf(13500)
                )
        );
        assertNull(ChatMessageResponse.SuggestedProduct.computeBadgeText(
                BigDecimal.valueOf(15000),
                BigDecimal.valueOf(15000)
        ));
        assertNull(ChatMessageResponse.SuggestedProduct.computeBadgeText(
                BigDecimal.valueOf(15000),
                BigDecimal.valueOf(16000)
        ));
        assertNull(ChatMessageResponse.SuggestedProduct.computeBadgeText(
                BigDecimal.ZERO,
                BigDecimal.ZERO
        ));
        assertNull(ChatMessageResponse.SuggestedProduct.computeBadgeText(
                BigDecimal.valueOf(100000),
                BigDecimal.valueOf(99900)
        ));
    }

    @Test
    void serializesUnifiedRichUiCardContract() {
        UUID productId = UUID.randomUUID();
        UUID recipeId = UUID.randomUUID();
        UUID voucherId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 11, 16, 0, 0, 0, ZoneOffset.UTC);

        ChatMessageResponse response = new ChatMessageResponse(
                "msg-1",
                "sess-1",
                ChatMode.AI,
                "BOT",
                "Trợ lý AI UrbanMart",
                ChatResponseType.PRODUCT_COMPARISON,
                "**So sánh** nhanh",
                List.of(new ChatMessageResponse.SuggestedProduct(
                        productId, "BIA-333", "Bia 333",
                        BigDecimal.valueOf(15000), BigDecimal.valueOf(13500),
                        "https://img", "Lon", 48, true, "Giảm 10%"
                )),
                List.of(new ChatMessageResponse.SuggestedRecipe(
                        recipeId, "Bò kho", "Món chính", "Thơm mùi sả quế", "https://rec", "Phù hợp bữa tối",
                        List.of(new ChatMessageResponse.SuggestedRecipeIngredient(
                                productId, "Bắp bò Úc", "https://bo",
                                BigDecimal.valueOf(125000), "Khay", 1, true, true
                        ))
                )),
                new ChatMessageResponse.ComparisonTable(
                        List.of("Tiêu chí", "Bia A", "Bia B"),
                        List.of(List.of("Giá bán", "24.000đ", "13.500đ"))
                ),
                List.of(new ChatMessageResponse.SuggestedVoucher(
                        voucherId, "URBAN30K", "Giảm 30k", PromotionType.FIXED,
                        BigDecimal.valueOf(30000), BigDecimal.valueOf(30000), BigDecimal.valueOf(200000),
                        now, false, BigDecimal.valueOf(20000), Set.of()
                )),
                List.of(new ChatMessageResponse.SuggestedOrder(
                        orderId, "UM-20261211-089", "DELIVERING", "Đang giao hàng",
                        BigDecimal.valueOf(245000), 4, null, now
                )),
                List.of("Gợi ý sản phẩm thêm 20k để dùng mã"),
                now
        );

        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(response));

        assertEquals("PRODUCT_COMPARISON", json.get("type").asString());
        assertEquals("Giảm 10%", json.get("suggestedProducts").get(0).get("badgeText").asString());
        JsonNode ingredient = json.get("suggestedRecipes").get(0).get("ingredients").get(0);
        assertEquals("Bắp bò Úc", ingredient.get("productName").asString());
        assertEquals(125000, ingredient.get("price").asInt());
        assertTrue(ingredient.get("isRequired").asBoolean());
        assertEquals("Tiêu chí", json.get("comparisonTable").get("headers").get(0).asString());
        assertEquals("URBAN30K", json.get("suggestedVouchers").get(0).get("code").asString());
        assertEquals("UM-20261211-089", json.get("suggestedOrders").get(0).get("orderCode").asString());
        assertTrue(json.get("suggestedOrders").get(0).get("estimatedDelivery").isNull());
    }
}
