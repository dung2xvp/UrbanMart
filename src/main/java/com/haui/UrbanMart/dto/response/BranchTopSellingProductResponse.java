package com.haui.UrbanMart.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record BranchTopSellingProductResponse(
        UUID productId,
        String sku,
        String productName,
        String imageUrl,
        long quantitySold,
        BigDecimal totalRevenue
) {
}
