package com.haui.UrbanMart.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record BranchHourlyRevenueResponse(
        LocalDate date,
        BigDecimal totalRevenue,
        String peakHour,
        List<HourlyRevenuePoint> hourlyData
) {
    public record HourlyRevenuePoint(
            String time,
            BigDecimal revenue,
            long orderCount
    ) {
    }
}
