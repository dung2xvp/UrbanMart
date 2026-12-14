package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.ChatMode;
import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.request.ChatRequest;
import com.haui.UrbanMart.dto.response.ProductResponse;
import com.haui.UrbanMart.entity.BranchInventory;
import com.haui.UrbanMart.entity.Product;
import com.haui.UrbanMart.repository.BranchInventoryRepository;
import com.haui.UrbanMart.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.data.domain.PageImpl;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogCommerceChatHandlerTest {

    @Test
    void productSearchAppliesExtractedMaxPriceAndComputesBadgeText() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(mock(ChatClient.class));
        ProductService productService = mock(ProductService.class);
        BranchInventoryRepository inventoryRepo = mock(BranchInventoryRepository.class);

        UUID branchId = UUID.randomUUID();
        UUID beerId = UUID.randomUUID();
        ProductResponse beer = product(beerId, "BIA-333", "Bia 333 Export lon 330ml",
                UUID.randomUUID(), "Bia", "Sabeco", "Lon",
                BigDecimal.valueOf(15000), BigDecimal.valueOf(13500), false, "Hương vị đậm đà", 20);

        when(productService.getProducts(eq(branchId), eq("bia"), any(), anyBoolean(), any(),
                any(), eq(BigDecimal.valueOf(25000)), eq(true), any(), any()))
                .thenReturn(new PageImpl<>(List.of(beer)));
        when(inventoryRepo.findAllByBranchIdAndProduct_IdIn(eq(branchId), any()))
                .thenReturn(List.of(inventory(beerId, 20, 2)));

        CatalogCommerceChatHandler handler = new CatalogCommerceChatHandler(
                builder, new ObjectMapper(), productService, inventoryRepo
        );

        ChatTurnResult result = handler.handle(new ChatIntentContext(
                UUID.randomUUID(),
                new ChatRequest(ChatMode.AI, "s-1", "Tìm giúp mình các loại bia dưới 25.000đ/lon", branchId, null, null),
                ChatIntent.PRODUCT_SEARCH,
                List.of()
        ));

        assertEquals(ChatResponseType.PRODUCT_LIST, result.type());
        assertEquals(1, result.suggestedProducts().size());
        assertEquals("Giảm 10%", result.suggestedProducts().get(0).badgeText());
        assertEquals(18, result.suggestedProducts().get(0).availableQuantity());
        verify(productService).getProducts(eq(branchId), eq("bia"), any(), anyBoolean(), any(),
                any(), eq(BigDecimal.valueOf(25000)), eq(true), any(), any());
    }

    @Test
    void comparisonBuildsDeterministicTableEvenWhenAiFails() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class, RETURNS_SELF);
        when(builder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.call()).thenThrow(new RuntimeException("timeout"));

        ProductService productService = mock(ProductService.class);
        BranchInventoryRepository inventoryRepo = mock(BranchInventoryRepository.class);
        UUID branchId = UUID.randomUUID();
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        UUID catId = UUID.randomUUID();

        ProductResponse p1 = product(id1, "BIA-1664", "Bia 1664 Blanc", catId, "Bia", "Kronenbourg", "Lon",
                BigDecimal.valueOf(24000), BigDecimal.valueOf(24000), false, "Thơm vỏ cam", 10);
        ProductResponse p2 = product(id2, "BIA-333", "Bia 333 Export", catId, "Bia", "Sabeco", "Lon",
                BigDecimal.valueOf(15000), BigDecimal.valueOf(13500), false, "Đậm đà", 30);

        when(productService.getProducts(eq(branchId), any(), any(), anyBoolean(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(p1, p2)));
        when(inventoryRepo.findAllByBranchIdAndProduct_IdIn(eq(branchId), any()))
                .thenReturn(List.of(inventory(id1, 10, 0), inventory(id2, 30, 0)));

        CatalogCommerceChatHandler handler = new CatalogCommerceChatHandler(
                builder, new ObjectMapper(), productService, inventoryRepo
        );

        ChatTurnResult result = handler.handle(new ChatIntentContext(
                UUID.randomUUID(),
                new ChatRequest(ChatMode.AI, "s-2", "Bia 1664 Blanc và Bia 333 khác nhau thế nào?", branchId, null, null),
                ChatIntent.PRODUCT_COMPARISON,
                List.of()
        ));

        assertEquals(ChatResponseType.PRODUCT_COMPARISON, result.type());
        assertNotNull(result.comparisonTable());
        assertEquals(3, result.comparisonTable().headers().size());
        assertTrue(result.comparisonTable().rows().size() >= 4);
        assertEquals(2, result.suggestedProducts().size());
    }

    @Test
    void outOfStockSubstituteReturnsInStockProductsInSameCategory() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(mock(ChatClient.class));
        ProductService productService = mock(ProductService.class);
        BranchInventoryRepository inventoryRepo = mock(BranchInventoryRepository.class);

        UUID branchId = UUID.randomUUID();
        UUID meatCatId = UUID.randomUUID();
        UUID breastId = UUID.randomUUID();
        UUID thighId = UUID.randomUUID();

        ProductResponse breast = product(breastId, "GA-01", "Ức gà phi lê", meatCatId, "Thịt gia cầm", "C.P", "Khay",
                BigDecimal.valueOf(55000), BigDecimal.valueOf(55000), true, "Tươi trong ngày", 0);
        ProductResponse thigh = product(thighId, "GA-02", "Đùi gà lọc xương", meatCatId, "Thịt gia cầm", "C.P", "Khay",
                BigDecimal.valueOf(62000), BigDecimal.valueOf(62000), true, "Phù hợp áp chảo", 12);

        when(productService.getProducts(eq(branchId), any(), eq(null), anyBoolean(), any(), any(), any(), eq(null), any(), any()))
                .thenReturn(new PageImpl<>(List.of(breast)));
        when(productService.getProducts(eq(branchId), eq(null), eq(meatCatId), anyBoolean(), any(), any(), any(), eq(true), any(), any()))
                .thenReturn(new PageImpl<>(List.of(thigh)));
        when(inventoryRepo.findAllByBranchIdAndProduct_IdIn(eq(branchId), any()))
                .thenReturn(List.of(inventory(breastId, 0, 0), inventory(thighId, 12, 0)));

        CatalogCommerceChatHandler handler = new CatalogCommerceChatHandler(
                builder, new ObjectMapper(), productService, inventoryRepo
        );

        ChatTurnResult result = handler.handle(new ChatIntentContext(
                UUID.randomUUID(),
                new ChatRequest(ChatMode.AI, "s-3", "Chi nhánh này hết ức gà rồi thì dùng thịt gì thay thế để áp chảo?", branchId, null, null),
                ChatIntent.PRODUCT_COMPARISON,
                List.of()
        ));

        assertEquals(ChatResponseType.PRODUCT_LIST, result.type());
        assertEquals(1, result.suggestedProducts().size());
        assertEquals(thighId, result.suggestedProducts().get(0).id());
        assertTrue(result.suggestedProducts().get(0).inStock());
    }

    @Test
    void productDetailFallsBackHonestlyWhenDescriptionMissing() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class, RETURNS_SELF);
        when(builder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.call()).thenThrow(new RuntimeException("error"));

        ProductService productService = mock(ProductService.class);
        BranchInventoryRepository inventoryRepo = mock(BranchInventoryRepository.class);
        UUID branchId = UUID.randomUUID();
        UUID chickenId = UUID.randomUUID();

        ProductResponse chicken = product(chickenId, "GA-CP", "Đùi gà C.P khay 500g", UUID.randomUUID(),
                "Thịt gia cầm", "C.P", "Khay", BigDecimal.valueOf(48000), BigDecimal.valueOf(48000), true, null, 8);

        when(productService.getProducts(eq(branchId), any(), any(), anyBoolean(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(chicken)));
        when(inventoryRepo.findAllByBranchIdAndProduct_IdIn(eq(branchId), any()))
                .thenReturn(List.of(inventory(chickenId, 8, 0)));

        CatalogCommerceChatHandler handler = new CatalogCommerceChatHandler(
                builder, new ObjectMapper(), productService, inventoryRepo
        );

        ChatTurnResult result = handler.handle(new ChatIntentContext(
                UUID.randomUUID(),
                new ChatRequest(ChatMode.AI, "s-4", "Đùi gà C.P khay 500g là hàng tươi trong ngày hay đông lạnh?", branchId, null, null),
                ChatIntent.PRODUCT_DETAIL,
                List.of()
        ));

        assertEquals(ChatResponseType.PRODUCT_LIST, result.type());
        assertTrue(result.replyText().contains("Hàng tươi trong ngày"));
        assertTrue(result.replyText().contains("chưa có mô tả chi tiết"));
    }

    @Test
    void resolvesComparisonProductsFromRecentHistoryWhenPronounUsed() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        when(builder.build()).thenReturn(chatClient);

        ProductService productService = mock(ProductService.class);
        BranchInventoryRepository inventoryRepo = mock(BranchInventoryRepository.class);
        UUID branchId = UUID.randomUUID();
        UUID beefId = UUID.randomUUID();
        UUID porkId = UUID.randomUUID();

        ProductResponse beef = product(beefId, "BO-THAN", "Thịt bò thăn", UUID.randomUUID(),
                "Thịt", "UrbanMart", "kg", BigDecimal.valueOf(250000), BigDecimal.valueOf(250000), true, null, 12);
        ProductResponse pork = product(porkId, "HEO-BACHI", "Thịt heo ba chỉ", UUID.randomUUID(),
                "Thịt", "UrbanMart", "kg", BigDecimal.valueOf(150000), BigDecimal.valueOf(150000), true, null, 10);

        when(productService.getProducts(eq(branchId), any(), any(), anyBoolean(), any(), any(), any(), any(), any(), any()))
                .thenReturn(org.springframework.data.domain.Page.empty());
        when(productService.getProducts(eq(branchId), org.mockito.ArgumentMatchers.argThat(k -> k != null && k.contains("bo")), any(), anyBoolean(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(beef)));
        when(productService.getProducts(eq(branchId), org.mockito.ArgumentMatchers.argThat(k -> k != null && k.contains("heo")), any(), anyBoolean(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(pork)));
        when(inventoryRepo.findAllByBranchIdAndProduct_IdIn(eq(branchId), any()))
                .thenReturn(List.of(inventory(beefId, 12, 0), inventory(porkId, 10, 0)));

        CatalogCommerceChatHandler handler = new CatalogCommerceChatHandler(
                builder, new ObjectMapper(), productService, inventoryRepo
        );

        List<ChatHistoryEntry> history = List.of(
                new ChatHistoryEntry("USER", "Gợi ý sản phẩm thịt", ChatResponseType.TEXT),
                new ChatHistoryEntry("BOT", "Mình tìm thấy 2 sản phẩm phù hợp: Thịt bò thăn, Thịt heo ba chỉ.", ChatResponseType.PRODUCT_LIST)
        );

        ChatTurnResult result = handler.handle(new ChatIntentContext(
                UUID.randomUUID(),
                new ChatRequest(ChatMode.AI, "s-5", "So sánh các sản phẩm này", branchId, null, null),
                ChatIntent.PRODUCT_COMPARISON,
                history
        ));

        assertEquals(ChatResponseType.PRODUCT_COMPARISON, result.type());
        assertEquals(2, result.suggestedProducts().size());
    }

    private static ProductResponse product(
            UUID id, String sku, String name, UUID catId, String catName, String brandName,
            String unit, BigDecimal base, BigDecimal display, boolean dailyFresh, String desc, int stock
    ) {
        return new ProductResponse(
                id, sku, name, desc, catId, catName, UUID.randomUUID(), brandName,
                unit, base, display, null, null, null, dailyFresh, null, stock, stock > 0
        );
    }

    private static BranchInventory inventory(UUID productId, int stock, int reserved) {
        Product p = new Product();
        p.setId(productId);
        BranchInventory inv = new BranchInventory();
        inv.setProduct(p);
        inv.setStockQuantity(stock);
        inv.setReservedQuantity(reserved);
        return inv;
    }
}
