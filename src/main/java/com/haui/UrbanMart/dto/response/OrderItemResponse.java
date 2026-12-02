package com.haui.UrbanMart.dto.response;

import com.haui.UrbanMart.entity.OrderItem;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@AllArgsConstructor
public class OrderItemResponse {
    private UUID orderItemId;
    private UUID productId;
    private String productName;
    private String sku;
    private String imageUrl;
    private String unit;
    private int quantity;
    private BigDecimal unitPrice;
    private BigDecimal totalPrice;
    private boolean reviewed;
    private boolean canReview;

    public static OrderItemResponse from(OrderItem item) {
        return from(item, false, false);
    }

    public static OrderItemResponse from(
            OrderItem item,
            boolean reviewed,
            boolean canReview
    ) {
        return new OrderItemResponse(
                item.getId(),
                item.getProduct() == null ? null : item.getProduct().getId(),
                item.getProductName(),
                item.getSku(),
                item.getImageUrl(),
                item.getUnit(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getTotalPrice(),
                reviewed,
                canReview
        );
    }
}
