package com.haui.UrbanMart.dto.response;

import java.math.BigDecimal;

public record BranchRevenueTodayResponse(
        BigDecimal todayRevenue,
        BigDecimal yesterdayRevenue,
        BigDecimal growthRate,
        boolean isIncrease,
        BigDecimal targetRevenue,
        BigDecimal targetAchievementPercentage
) {
}
