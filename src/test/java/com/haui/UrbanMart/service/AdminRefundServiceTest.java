package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.request.CompleteRefundRequest;
import com.haui.UrbanMart.entity.Order;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.entity.PaymentStatus;
import com.haui.UrbanMart.exception.ConflictException;
import com.haui.UrbanMart.repository.OrderRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminRefundServiceTest {

    @Test
    void completesRefundAndStoresReference() {
        UUID orderId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Order order = pendingRefund(orderId);
        OrderRepository orderRepository = mock(OrderRepository.class);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.completeRefund(orderId, adminId, "BANK-REF-001"))
                .thenAnswer(invocation -> {
                    order.setPaymentStatus(PaymentStatus.REFUNDED);
                    order.setRefundRequired(false);
                    order.setRefundReference("BANK-REF-001");
                    order.setRefundedAt(OffsetDateTime.now());
                    return 1;
                });
        when(orderRepository.clearPaymentRefundRequired(orderId)).thenReturn(1);

        var result = new AdminRefundService(orderRepository).completeRefund(
                orderId,
                adminId,
                new CompleteRefundRequest(" BANK-REF-001 ")
        );

        assertEquals(PaymentStatus.REFUNDED, result.paymentStatus());
        assertEquals("BANK-REF-001", result.refundReference());
        assertFalse(result.refundRequired());
        verify(orderRepository).clearPaymentRefundRequired(orderId);
    }

    @Test
    void allowsRetryWithSameReferenceWithoutRepeatingDatabaseTransition() {
        UUID orderId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Order order = pendingRefund(orderId);
        order.setPaymentStatus(PaymentStatus.REFUNDED);
        order.setRefundRequired(false);
        order.setRefundReference("BANK-REF-001");
        order.setRefundedAt(OffsetDateTime.now());
        OrderRepository orderRepository = mock(OrderRepository.class);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        var result = new AdminRefundService(orderRepository).completeRefund(
                orderId,
                adminId,
                new CompleteRefundRequest("BANK-REF-001")
        );

        assertEquals(PaymentStatus.REFUNDED, result.paymentStatus());
        verify(orderRepository, never()).completeRefund(orderId, adminId, "BANK-REF-001");
    }

    @Test
    void refusesToCompleteWhenThereIsNoSuccessfulPaymentToReconcile() {
        UUID orderId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Order order = pendingRefund(orderId);
        OrderRepository orderRepository = mock(OrderRepository.class);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.completeRefund(orderId, adminId, "BANK-REF-001"))
                .thenReturn(1);
        when(orderRepository.clearPaymentRefundRequired(orderId)).thenReturn(0);

        assertThrows(
                ConflictException.class,
                () -> new AdminRefundService(orderRepository).completeRefund(
                        orderId,
                        adminId,
                        new CompleteRefundRequest("BANK-REF-001")
                )
        );
    }

    private Order pendingRefund(UUID orderId) {
        Order order = new Order();
        order.setId(orderId);
        order.setOrderCode("UM-REFUND-001");
        order.setCustomerFullName("Test Customer");
        order.setTotalAmount(new BigDecimal("100000"));
        order.setStatus(OrderStatus.CANCELLED);
        order.setPaymentStatus(PaymentStatus.REFUND_PENDING);
        order.setRefundRequired(true);
        order.setCancelledAt(OffsetDateTime.now());
        return order;
    }
}
