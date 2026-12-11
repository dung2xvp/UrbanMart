package com.haui.UrbanMart.service.chat;

import com.haui.UrbanMart.dto.ChatMode;
import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.request.ChatRequest;
import com.haui.UrbanMart.entity.Branch;
import com.haui.UrbanMart.entity.Order;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.repository.BranchRepository;
import com.haui.UrbanMart.repository.OrderItemRepository;
import com.haui.UrbanMart.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderPolicyChatHandlerTest {

    @Test
    void orderLookupByCodeFetchesOnlyCurrentCustomersOrder() {
        OrderRepository orderRepo = mock(OrderRepository.class);
        OrderItemRepository itemRepo = mock(OrderItemRepository.class);
        BranchRepository branchRepo = mock(BranchRepository.class);

        UUID customerId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        OffsetDateTime created = OffsetDateTime.of(2026, 12, 11, 8, 30, 0, 0, ZoneOffset.UTC);
        OffsetDateTime eta = OffsetDateTime.of(2026, 12, 11, 9, 30, 0, 0, ZoneOffset.UTC);

        Order order = new Order();
        order.setId(orderId);
        order.setOrderCode("UM-20261211-089");
        order.setStatus(OrderStatus.SHIPPING);
        order.setTotalAmount(BigDecimal.valueOf(245000));
        order.setEstimatedDeliveryTime(eta);
        order.setCreatedAt(created);

        when(orderRepo.findByOrderCodeIgnoreCaseAndCustomer_Id("UM-20261211-089", customerId))
                .thenReturn(Optional.of(order));
        when(itemRepo.countByOrder_Id(orderId)).thenReturn(4);

        OrderPolicyChatHandler handler = new OrderPolicyChatHandler(orderRepo, itemRepo, branchRepo);
        ChatTurnResult result = handler.handle(new ChatIntentContext(
                customerId,
                new ChatRequest(ChatMode.AI, "s-1", "Kiểm tra đơn UM-20261211-089 giúp mình", branchId, null, null),
                ChatIntent.ORDER_LOOKUP,
                List.of()
        ));

        assertEquals(ChatResponseType.ORDER_STATUS, result.type());
        assertEquals(1, result.suggestedOrders().size());
        assertEquals("Đang giao hàng", result.suggestedOrders().get(0).statusLabel());
        assertEquals(4, result.suggestedOrders().get(0).itemCount());
        assertNotNull(result.suggestedOrders().get(0).estimatedDelivery());
    }

    @Test
    void orderLookupRecentHandlesNullEstimatedDelivery() {
        OrderRepository orderRepo = mock(OrderRepository.class);
        OrderItemRepository itemRepo = mock(OrderItemRepository.class);
        BranchRepository branchRepo = mock(BranchRepository.class);

        UUID customerId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        Order order = new Order();
        order.setId(orderId);
        order.setOrderCode("UM-20261211-090");
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(BigDecimal.valueOf(120000));
        order.setEstimatedDeliveryTime(null);
        order.setCreatedAt(OffsetDateTime.now(ZoneOffset.UTC));

        when(orderRepo.findAllByCustomer_IdOrderByCreatedAtDesc(eq(customerId), any()))
                .thenReturn(new PageImpl<>(List.of(order)));
        when(itemRepo.countByOrder_Id(orderId)).thenReturn(2);

        OrderPolicyChatHandler handler = new OrderPolicyChatHandler(orderRepo, itemRepo, branchRepo);
        ChatTurnResult result = handler.handle(new ChatIntentContext(
                customerId,
                new ChatRequest(ChatMode.AI, "s-2", "Đơn hàng gần nhất của mình đang giao tới đâu rồi?", UUID.randomUUID(), null, null),
                ChatIntent.ORDER_LOOKUP,
                List.of()
        ));

        assertEquals(ChatResponseType.ORDER_STATUS, result.type());
        assertEquals("Chờ xác nhận", result.suggestedOrders().get(0).statusLabel());
        assertNull(result.suggestedOrders().get(0).estimatedDelivery());
    }

    @Test
    void branchPolicyIncludesOpeningHoursShippingBandsAndReturnPolicy() {
        OrderRepository orderRepo = mock(OrderRepository.class);
        OrderItemRepository itemRepo = mock(OrderItemRepository.class);
        BranchRepository branchRepo = mock(BranchRepository.class);

        UUID branchId = UUID.randomUUID();
        Branch branch = new Branch();
        branch.setId(branchId);
        branch.setName("UrbanMart Cầu Giấy");
        branch.setAddress("123 Xuân Thủy, Cầu Giấy, Hà Nội");
        branch.setPhone("0241234567");
        branch.setDeliveryRadiusKm(BigDecimal.valueOf(40));
        Map<String, String> hours = new LinkedHashMap<>();
        hours.put("T2-CN", "07:00 - 22:00");
        branch.setOpeningHours(hours);
        when(branchRepo.findById(branchId)).thenReturn(Optional.of(branch));

        OrderPolicyChatHandler handler = new OrderPolicyChatHandler(orderRepo, itemRepo, branchRepo);
        ChatTurnResult result = handler.handle(new ChatIntentContext(
                UUID.randomUUID(),
                new ChatRequest(ChatMode.AI, "s-3", "Chi nhánh này mở cửa đến mấy giờ tối?", branchId, null, null),
                ChatIntent.BRANCH_POLICY,
                List.of()
        ));

        assertEquals(ChatResponseType.BRANCH_POLICY, result.type());
        assertTrue(result.replyText().contains("UrbanMart Cầu Giấy"));
        assertTrue(result.replyText().contains("07:00 - 22:00"));
        assertTrue(result.replyText().contains("300.000đ"));
        assertTrue(result.replyText().contains("72 giờ"));
    }
}
