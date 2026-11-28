package com.haui.UrbanMart.dto.response;

import java.math.BigDecimal;

public record BranchOrdersTodayResponse(
        long totalOrders,
        long posOrders,
        long onlineOrders,
        long completedOrders,
        long cancelledOrders,
        BigDecimal completionRate,
        BigDecimal growthRate
) {
}
