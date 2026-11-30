package com.haui.UrbanMart.dto.response;

import com.haui.UrbanMart.entity.Order;
import com.haui.UrbanMart.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record OrderRefundResponse(
        UUID orderId,
        String orderCode,
        String customerFullName,
        BigDecimal amount,
        PaymentStatus paymentStatus,
        String cancelReason,
        OffsetDateTime cancelledAt,
        boolean refundRequired,
        String refundReference,
        OffsetDateTime refundedAt,
        UUID refundedBy
) {
    public static OrderRefundResponse from(Order order) {
        return new OrderRefundResponse(
                order.getId(),
                order.getOrderCode(),
                order.getCustomerFullName(),
                order.getTotalAmount(),
                order.getPaymentStatus(),
                order.getCancelReason(),
                order.getCancelledAt(),
                order.isRefundRequired(),
                order.getRefundReference(),
                order.getRefundedAt(),
                order.getRefundedBy() == null ? null : order.getRefundedBy().getId()
        );
    }
}
