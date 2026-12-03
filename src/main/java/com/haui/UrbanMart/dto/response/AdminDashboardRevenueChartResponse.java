package com.haui.UrbanMart.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AdminDashboardRevenueChartResponse(
        LocalDate fromDate,
        LocalDate toDate,
        Summary summary,
        List<SeriesPoint> series
) {
    public record Summary(
            BigDecimal peakRevenue,
            LocalDate peakRevenueDate,
            BigDecimal kpiCompletionRate,
            long peakOrders,
            String peakHoursLabel
    ) {
    }

    public record SeriesPoint(
            LocalDate date,
            String dayOfWeekLabel,
            BigDecimal actualRevenue,
            BigDecimal targetRevenue,
            long orderCount,
            BigDecimal orderGrowthPercent
    ) {
    }
}
