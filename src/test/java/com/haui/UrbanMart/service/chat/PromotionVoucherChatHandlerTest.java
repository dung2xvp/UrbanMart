package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.ChatMode;
import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.request.ChatRequest;
import com.haui.UrbanMart.dto.response.ProductResponse;
import com.haui.UrbanMart.dto.response.VoucherIneligibilityReason;
import com.haui.UrbanMart.dto.response.VoucherResponse;
import com.haui.UrbanMart.dto.response.VoucherStatus;
import com.haui.UrbanMart.entity.BranchInventory;
import com.haui.UrbanMart.entity.Product;
import com.haui.UrbanMart.entity.PromotionType;
import com.haui.UrbanMart.repository.BranchInventoryRepository;
import com.haui.UrbanMart.service.OrderService;
import com.haui.UrbanMart.service.ProductService;
import com.haui.UrbanMart.service.VoucherService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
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

class PromotionVoucherChatHandlerTest {

    @Test
    void discountedFreshProductsQueryReturnsOnlyDailyFreshDiscountedItems() {
        ProductService productService = mock(ProductService.class);
        BranchInventoryRepository inventoryRepo = mock(BranchInventoryRepository.class);
        VoucherService voucherService = mock(VoucherService.class);
        OrderService orderService = mock(OrderService.class);

        UUID branchId = UUID.randomUUID();
        UUID freshId = UUID.randomUUID();
        UUID dryId = UUID.randomUUID();

        ProductResponse freshSale = new ProductResponse(
                freshId, "RAU-01", "Rau cải hữu cơ", null, UUID.randomUUID(), "Rau củ",
                UUID.randomUUID(), "VinEco", "Gói",
                BigDecimal.valueOf(20000), BigDecimal.valueOf(16000), BigDecimal.valueOf(20),
                null, null, true, null, 15, true
        );
        ProductResponse drySale = new ProductResponse(
                dryId, "MI-01", "Mì gói", null, UUID.randomUUID(), "Mì",
                UUID.randomUUID(), "Acecook", "Gói",
                BigDecimal.valueOf(10000), BigDecimal.valueOf(8000), BigDecimal.valueOf(20),
                null, null, false, null, 50, true
        );

        when(productService.getProducts(eq(branchId), any(), any(), anyBoolean(), any(), any(), any(), eq(true), any(), any()))
                .thenReturn(new PageImpl<>(List.of(freshSale, drySale)));
        when(inventoryRepo.findAllByBranchIdAndProduct_IdIn(eq(branchId), any()))
                .thenReturn(List.of(inventory(freshId, 15)));

        PromotionVoucherChatHandler handler = new PromotionVoucherChatHandler(
                productService, inventoryRepo, voucherService, orderService
        );

        ChatTurnResult result = handler.handle(new ChatIntentContext(
                UUID.randomUUID(),
                new ChatRequest(ChatMode.AI, "s-1", "Hôm nay có mặt hàng tươi sống nào đang giảm giá không?", branchId, null, null),
                ChatIntent.PROMOTION_VOUCHER,
                List.of()
        ));

        assertEquals(ChatResponseType.PRODUCT_LIST, result.type());
        assertEquals(1, result.suggestedProducts().size());
        assertEquals(freshId, result.suggestedProducts().get(0).id());
        assertEquals("Giảm 20%", result.suggestedProducts().get(0).badgeText());
    }

    @Test
    void voucherOptimizationUsesStatedAmountComputesGapAndFreeship() {
        ProductService productService = mock(ProductService.class);
        BranchInventoryRepository inventoryRepo = mock(BranchInventoryRepository.class);
        VoucherService voucherService = mock(VoucherService.class);
        OrderService orderService = mock(OrderService.class);

        UUID customerId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID voucherId = UUID.randomUUID();
        OffsetDateTime end = OffsetDateTime.of(2026, 12, 31, 23, 59, 59, 0, ZoneOffset.UTC);

        when(orderService.getCartVoucherContext(customerId, branchId))
                .thenReturn(new OrderService.CartVoucherContext(false, BigDecimal.ZERO, Map.of()));

        VoucherResponse voucher = new VoucherResponse(
                voucherId, "URBAN30K", "Giảm 30.000đ cho đơn từ 200.000đ", null,
                PromotionType.FIXED, BigDecimal.valueOf(30000), BigDecimal.valueOf(30000),
                BigDecimal.valueOf(200000), end.minusDays(30), end,
                branchId, 100, 10, 1, true,
                new VoucherResponse.Conditions(false, Set.of(), Set.of()),
                end.minusDays(30), end.minusDays(30),
                false, 0, VoucherStatus.NOT_ELIGIBLE,
                false, List.of(VoucherIneligibilityReason.MIN_ORDER_VALUE)
        );
        when(voucherService.getPublicVouchers(any(), eq(true), any(), eq(customerId), eq(branchId)))
                .thenReturn(new PageImpl<>(List.of(voucher)));

        PromotionVoucherChatHandler handler = new PromotionVoucherChatHandler(
                productService, inventoryRepo, voucherService, orderService
        );

        ChatTurnResult result = handler.handle(new ChatIntentContext(
                customerId,
                new ChatRequest(ChatMode.AI, "s-2", "Đơn hàng của mình đang 180k thì dùng được voucher nào?", branchId, null, null),
                ChatIntent.PROMOTION_VOUCHER,
                List.of()
        ));

        assertEquals(ChatResponseType.VOUCHER_LIST, result.type());
        assertEquals(1, result.suggestedVouchers().size());
        assertFalse(result.suggestedVouchers().get(0).canApply());
        assertEquals(0, BigDecimal.valueOf(20000).compareTo(result.suggestedVouchers().get(0).amountToMinOrder()));
        assertTrue(result.replyText().contains("20.000đ"));
        assertTrue(result.replyText().contains("120.000đ"));
        assertTrue(result.quickReplies().stream().anyMatch(q -> q.contains("20.000đ")));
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
