package com.haui.UrbanMart.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record AdminDashboardCategoryRevenueResponse(
        String periodLabel,
        long totalCategories,
        List<CategoryRevenue> categories
) {
    public record CategoryRevenue(
            UUID categoryId,
            String categoryName,
            BigDecimal amount,
            BigDecimal percentage
    ) {
    }
}
