package com.haui.UrbanMart.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record AdminDashboardTopBranchesResponse(
        long totalBranches,
        List<BranchRevenue> items
) {
    public record BranchRevenue(
            int rank,
            UUID branchId,
            String branchName,
            String addressShort,
            BigDecimal revenue,
            BigDecimal kpiPercent,
            BigDecimal momGrowthPercent
    ) {
    }
}
