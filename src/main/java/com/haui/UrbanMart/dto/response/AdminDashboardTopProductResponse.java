package com.haui.UrbanMart.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record AdminDashboardTopProductResponse(
        UUID productId,
        String sku,
        String productName,
        String unit,
        String imageUrl,
        UUID categoryId,
        String categoryName,
        long soldQuantity,
        String soldUnit,
        BigDecimal revenue,
        BigDecimal gmvContributionPercent,
        long totalStock,
        String stockLevel,
        String stockLevelLabel,
        String salesStatus,
        String salesStatusLabel
) {
}
