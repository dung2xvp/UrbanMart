package com.haui.UrbanMart.dto.response;

import com.haui.UrbanMart.entity.OrderReturn;
import com.haui.UrbanMart.entity.OrderReturnItem;
import com.haui.UrbanMart.entity.OrderReturnStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record OrderReturnResponse(
        UUID id,
        UUID orderId,
        String orderCode,
        UUID customerId,
        String customerName,
        OrderReturnStatus status,
        String reason,
        String adminNote,
        UUID reviewedBy,
        OffsetDateTime reviewedAt,
        OffsetDateTime receivedAt,
        BigDecimal refundAmount,
        String refundReference,
        String refundRequestId,
        UUID refundedBy,
        OffsetDateTime refundedAt,
        OffsetDateTime createdAt,
        List<OrderReturnItemResponse> items
) {
    public static OrderReturnResponse from(OrderReturn orderReturn) {
        List<OrderReturnItemResponse> items = orderReturn.getItems().stream()
                .map(OrderReturnItemResponse::from)
                .toList();
        return new OrderReturnResponse(
                orderReturn.getId(),
                orderReturn.getOrder().getId(),
                orderReturn.getOrder().getOrderCode(),
                orderReturn.getCustomer().getId(),
                orderReturn.getCustomer().getFullName(),
                orderReturn.getStatus(),
                orderReturn.getReason(),
                orderReturn.getAdminNote(),
                orderReturn.getReviewedBy() == null
                        ? null : orderReturn.getReviewedBy().getId(),
                orderReturn.getReviewedAt(),
                orderReturn.getReceivedAt(),
                orderReturn.getRefundAmount(),
                orderReturn.getRefundReference(),
                orderReturn.getRefundRequestId(),
                orderReturn.getRefundedBy() == null
                        ? null : orderReturn.getRefundedBy().getId(),
                orderReturn.getRefundedAt(),
                orderReturn.getCreatedAt(),
                items
        );
    }
}
