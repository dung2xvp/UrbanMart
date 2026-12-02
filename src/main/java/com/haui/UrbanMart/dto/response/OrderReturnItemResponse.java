package com.haui.UrbanMart.dto.response;

import com.haui.UrbanMart.entity.OrderReturnItem;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderReturnItemResponse(
        UUID id,
        UUID orderItemId,
        String productName,
        String sku,
        String imageUrl,
        String unit,
        int purchasedQuantity,
        int requestedQuantity,
        int approvedQuantity,
        int receivedQuantity,
        int sellableQuantity,
        BigDecimal refundAmount
) {
    public static OrderReturnItemResponse from(OrderReturnItem item) {
        var orderItem = item.getOrderItem();
        return new OrderReturnItemResponse(
                item.getId(),
                orderItem.getId(),
                orderItem.getProductName(),
                orderItem.getSku(),
                orderItem.getImageUrl(),
                orderItem.getUnit(),
                orderItem.getQuantity(),
                item.getRequestedQuantity(),
                item.getApprovedQuantity(),
                item.getReceivedQuantity(),
                item.getSellableQuantity(),
                item.getRefundAmount()
        );
    }
}
