package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.ChatMode;
import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.request.ChatRequest;
import com.haui.UrbanMart.dto.response.ProductResponse;
import com.haui.UrbanMart.dto.response.RecipeAiSuggestionsResponse;
import com.haui.UrbanMart.entity.BranchInventory;
import com.haui.UrbanMart.entity.FoodTag;
import com.haui.UrbanMart.entity.Product;
import com.haui.UrbanMart.exception.ConflictException;
import com.haui.UrbanMart.repository.BranchInventoryRepository;
import com.haui.UrbanMart.repository.ProductRepository;
import com.haui.UrbanMart.service.ProductService;
import com.haui.UrbanMart.service.RecipeAiSuggestionService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecipeHealthChatHandlerTest {

    @Test
    void recipeSuggestionMapsIngredientsAndReflectsBranchInventory() {
        RecipeAiSuggestionService ragService = mock(RecipeAiSuggestionService.class);
        ProductService productService = mock(ProductService.class);
        ProductRepository productRepo = mock(ProductRepository.class);
        BranchInventoryRepository inventoryRepo = mock(BranchInventoryRepository.class);

        UUID branchId = UUID.randomUUID();
        UUID recipeId = UUID.randomUUID();
        UUID beefId = UUID.randomUUID();
        UUID spiceId = UUID.randomUUID();

        when(ragService.suggest("Cho tôi nguyên liệu làm món bò kho")).thenReturn(
                new RecipeAiSuggestionsResponse("Cho tôi nguyên liệu làm món bò kho", List.of(
                        new RecipeAiSuggestionsResponse.Suggestion(
                                recipeId, "Bò kho truyền thống", "Món chính", "Thơm mùi sả quế", null, "Phù hợp bữa tối",
                                List.of(
                                        new RecipeAiSuggestionsResponse.Ingredient(beefId, "Bắp bò Úc", null, BigDecimal.valueOf(125000), "Khay", 1, true, true, null),
                                        new RecipeAiSuggestionsResponse.Ingredient(spiceId, "Gói gia vị bò kho", null, BigDecimal.valueOf(12000), "Gói", 1, true, true, null)
                                )
                        )
                ))
        );
        when(inventoryRepo.findAllByBranchIdAndProduct_IdIn(eq(branchId), any()))
                .thenReturn(List.of(inventory(beefId, 5), inventory(spiceId, 0)));
        when(productRepo.findWithFoodTagsByIdIn(any())).thenReturn(List.of());

        RecipeHealthChatHandler handler = new RecipeHealthChatHandler(ragService, productService, productRepo, inventoryRepo);
        ChatTurnResult result = handler.handle(new ChatIntentContext(
                UUID.randomUUID(),
                new ChatRequest(ChatMode.AI, "s-1", "Cho tôi nguyên liệu làm món bò kho", branchId, null, null),
                ChatIntent.RECIPE_SUGGESTION,
                List.of()
        ));

        assertEquals(ChatResponseType.RECIPE_LIST, result.type());
        assertEquals(1, result.suggestedRecipes().size());
        assertEquals("Bắp bò Úc", result.suggestedRecipes().get(0).ingredients().get(0).productName());
        assertTrue(result.suggestedRecipes().get(0).ingredients().get(0).activeProduct());
        assertFalse(result.suggestedRecipes().get(0).ingredients().get(1).activeProduct());
    }

    @Test
    void recipeSuggestionFallsBackGracefullyWhenRagThrowsConflict() {
        RecipeAiSuggestionService ragService = mock(RecipeAiSuggestionService.class);
        when(ragService.suggest(any())).thenThrow(new ConflictException("Chưa đồng bộ"));

        RecipeHealthChatHandler handler = new RecipeHealthChatHandler(
                ragService, mock(ProductService.class), mock(ProductRepository.class), mock(BranchInventoryRepository.class)
        );
        ChatTurnResult result = handler.handle(new ChatIntentContext(
                UUID.randomUUID(),
                new ChatRequest(ChatMode.AI, "s-2", "Tối nay ăn gì nhanh gọn?", UUID.randomUUID(), null, null),
                ChatIntent.RECIPE_SUGGESTION,
                List.of()
        ));

        assertEquals(ChatResponseType.TEXT, result.type());
        assertTrue(result.suggestedRecipes().isEmpty());
    }

    @Test
    void seafoodAllergyFiltersOutRecipesWithSeafoodFoodTag() {
        RecipeAiSuggestionService ragService = mock(RecipeAiSuggestionService.class);
        ProductRepository productRepo = mock(ProductRepository.class);
        BranchInventoryRepository inventoryRepo = mock(BranchInventoryRepository.class);

        UUID branchId = UUID.randomUUID();
        UUID shrimpId = UUID.randomUUID();
        UUID chickenId = UUID.randomUUID();

        when(ragService.suggest(any())).thenReturn(new RecipeAiSuggestionsResponse("q", List.of(
                new RecipeAiSuggestionsResponse.Suggestion(
                        UUID.randomUUID(), "Lẩu Thái", "Món chính", "Chua cay", null, "Ngon",
                        List.of(new RecipeAiSuggestionsResponse.Ingredient(shrimpId, "Tôm sú", null, BigDecimal.valueOf(150000), "Khay", 1, true, true, null))
                ),
                new RecipeAiSuggestionsResponse.Suggestion(
                        UUID.randomUUID(), "Gà rang gừng", "Món chính", "Đậm đà", null, "An toàn",
                        List.of(new RecipeAiSuggestionsResponse.Ingredient(chickenId, "Đùi gà", null, BigDecimal.valueOf(60000), "Khay", 1, true, true, null))
                )
        )));

        Product shrimpProduct = new Product();
        shrimpProduct.setId(shrimpId);
        FoodTag seafoodTag = new FoodTag();
        seafoodTag.setCode("HAI_SAN");
        shrimpProduct.setFoodTags(Set.of(seafoodTag));

        when(productRepo.findWithFoodTagsByIdIn(any())).thenReturn(List.of(shrimpProduct));
        when(inventoryRepo.findAllByBranchIdAndProduct_IdIn(eq(branchId), any()))
                .thenReturn(List.of(inventory(shrimpId, 10), inventory(chickenId, 10)));

        RecipeHealthChatHandler handler = new RecipeHealthChatHandler(
                ragService, mock(ProductService.class), productRepo, inventoryRepo
        );
        ChatTurnResult result = handler.handle(new ChatIntentContext(
                UUID.randomUUID(),
                new ChatRequest(ChatMode.AI, "s-3", "Tôi bị dị ứng hải sản, gợi ý giúp món ăn an toàn", branchId, null, null),
                ChatIntent.HEALTH_ALLERGY,
                List.of()
        ));

        assertEquals(ChatResponseType.RECIPE_LIST, result.type());
        assertEquals(1, result.suggestedRecipes().size());
        assertEquals("Gà rang gừng", result.suggestedRecipes().get(0).name());
    }

    @Test
    void diabeticProductHealthQueryReturnsProductListWithSafetyDisclaimer() {
        ProductService productService = mock(ProductService.class);
        ProductRepository productRepo = mock(ProductRepository.class);
        BranchInventoryRepository inventoryRepo = mock(BranchInventoryRepository.class);

        UUID branchId = UUID.randomUUID();
        UUID milkId = UUID.randomUUID();
        ProductResponse milk = new ProductResponse(
                milkId, "SUA-01", "Sữa tươi Vinamilk không đường 1L", "Không bổ sung đường",
                UUID.randomUUID(), "Sữa", UUID.randomUUID(), "Vinamilk", "Hộp",
                BigDecimal.valueOf(36000), BigDecimal.valueOf(36000), null, null, null, false, null, 20, true
        );

        when(productService.getProducts(eq(branchId), any(), any(), anyBoolean(), any(), any(), any(), eq(true), any(), any()))
                .thenReturn(new PageImpl<>(List.of(milk)));
        when(inventoryRepo.findAllByBranchIdAndProduct_IdIn(eq(branchId), any()))
                .thenReturn(List.of(inventory(milkId, 20)));
        when(productRepo.findWithFoodTagsByIdIn(any())).thenReturn(List.of());

        RecipeHealthChatHandler handler = new RecipeHealthChatHandler(
                mock(RecipeAiSuggestionService.class), productService, productRepo, inventoryRepo
        );
        ChatTurnResult result = handler.handle(new ChatIntentContext(
                UUID.randomUUID(),
                new ChatRequest(ChatMode.AI, "s-4", "Có bánh kẹo hay sữa nào dùng được cho người tiểu đường không?", branchId, null, null),
                ChatIntent.HEALTH_ALLERGY,
                List.of()
        ));

        assertEquals(ChatResponseType.PRODUCT_LIST, result.type());
        assertEquals(1, result.suggestedProducts().size());
        assertTrue(result.replyText().contains("bao bì"));
    }

    private static BranchInventory inventory(UUID productId, int stock) {
        Product p = new Product();
        p.setId(productId);
        BranchInventory inv = new BranchInventory();
        inv.setProduct(p);
        inv.setStockQuantity(stock);
        inv.setReservedQuantity(0);
        return inv;
    }
}
