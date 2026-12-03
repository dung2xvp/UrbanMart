package com.haui.UrbanMart.dto.response;

import java.math.BigDecimal;

public record AdminDashboardStatsResponse(
        long totalBranches,
        BigDecimal gmv,
        BigDecimal gmvGrowthPercent,
        BigDecimal targetGmv,
        BigDecimal targetAchievementPercent,
        long totalOrders,
        BigDecimal orderGrowthPercent,
        BigDecimal onTimeFulfillmentRate,
        BigDecimal aov,
        BigDecimal aovGrowthPercent,
        BigDecimal aovDiffAmount,
        long activeUsers,
        BigDecimal retentionRate,
        Long vipMembers
) {
}
