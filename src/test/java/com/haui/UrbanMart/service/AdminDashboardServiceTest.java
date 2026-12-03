package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.response.AdminDashboardRevenueChartResponse;
import com.haui.UrbanMart.dto.response.AdminDashboardStatsResponse;
import com.haui.UrbanMart.repository.AdminDashboardRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminDashboardServiceTest {

    @Test
    void statsCalculatesDashboardRatesAndLeavesVipUnavailable() {
        AdminDashboardRepository repository = mock(AdminDashboardRepository.class);
        when(repository.getStats(any(), any(), any(), any(), isNull()))
                .thenReturn(new AdminDashboardRepository.StatsRow(
                        48,
                        new BigDecimal("1200"),
                        new BigDecimal("1000"),
                        10,
                        8,
                        10,
                        9
                ));
        when(repository.getTargetGmv(null)).thenReturn(new BigDecimal("2000"));
        when(repository.getRetention(any(), any(), any(), any(), isNull()))
                .thenReturn(new AdminDashboardRepository.RetentionRow(10, 5));
        when(repository.countActiveCustomers()).thenReturn(128400L);

        AdminDashboardStatsResponse response =
                new AdminDashboardService(repository).getStats();

        assertEquals(48, response.totalBranches());
        assertEquals(new BigDecimal("20.0"), response.gmvGrowthPercent());
        assertEquals(new BigDecimal("60.0"), response.targetAchievementPercent());
        assertEquals(new BigDecimal("25.0"), response.orderGrowthPercent());
        assertEquals(new BigDecimal("90.0"), response.onTimeFulfillmentRate());
        assertEquals(new BigDecimal("120.00"), response.aov());
        assertEquals(new BigDecimal("50.0"), response.retentionRate());
        assertEquals(128400, response.activeUsers());
        assertNull(response.vipMembers());
    }

    @Test
    void revenueChartGroupsSeriesAndFindsPeakHours() {
        AdminDashboardRepository repository = mock(AdminDashboardRepository.class);
        when(repository.getRevenueBuckets(
                anyString(), any(OffsetDateTime.class), any(OffsetDateTime.class), isNull()
        )).thenReturn(List.of(
                new AdminDashboardRepository.RevenueBucketRow(
                        LocalDate.of(2026, 10, 1), new BigDecimal("10"), 2
                ),
                new AdminDashboardRepository.RevenueBucketRow(
                        LocalDate.of(2026, 10, 2), new BigDecimal("20"), 3
                )
        ));
        when(repository.getTargetGmv(null)).thenReturn(new BigDecimal("620"));
        when(repository.getHourlyRevenue(
                any(OffsetDateTime.class), any(OffsetDateTime.class), isNull()
        )).thenReturn(List.of(
                new AdminDashboardRepository.HourlyRevenueRow(17, new BigDecimal("10"), 1),
                new AdminDashboardRepository.HourlyRevenueRow(18, new BigDecimal("30"), 1),
                new AdminDashboardRepository.HourlyRevenueRow(19, new BigDecimal("1"), 1)
        ));

        AdminDashboardRevenueChartResponse response = new AdminDashboardService(repository)
                .getRevenueChart(
                        "DAY",
                        LocalDate.of(2026, 10, 1),
                        LocalDate.of(2026, 10, 2),
                        null
                );

        assertEquals(2, response.series().size());
        assertEquals(new BigDecimal("75.0"), response.summary().kpiCompletionRate());
        assertEquals(LocalDate.of(2026, 10, 2), response.summary().peakRevenueDate());
        assertEquals(new BigDecimal("50.0"), response.series().get(1).orderGrowthPercent());
        assertEquals("17h-19h", response.summary().peakHoursLabel());
    }

    @Test
    void exportCreatesPdfAndXlsxBinaryResponses() {
        AdminDashboardRepository repository = mock(AdminDashboardRepository.class);
        when(repository.getStats(any(), any(), any(), any(), isNull()))
                .thenReturn(new AdminDashboardRepository.StatsRow(
                        2, new BigDecimal("100"), new BigDecimal("80"),
                        4, 3, 0, 0
                ));
        when(repository.getTargetGmv(null)).thenReturn(new BigDecimal("200"));
        when(repository.getRetention(any(), any(), any(), any(), isNull()))
                .thenReturn(new AdminDashboardRepository.RetentionRow(0, 0));
        when(repository.countActiveCustomers()).thenReturn(10L);

        AdminDashboardService service = new AdminDashboardService(repository);
        AdminDashboardService.ExportFile pdf =
                service.export("PDF", "SUMMARY", "MONTH", YearMonth.of(2026, 10), null);
        AdminDashboardService.ExportFile xlsx =
                service.export("XLSX", "SUMMARY", "MONTH", YearMonth.of(2026, 10), null);

        assertEquals("application/pdf", pdf.contentType());
        assertEquals("%PDF", new String(pdf.content(), 0, 4));
        assertEquals(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                xlsx.contentType()
        );
        assertEquals("PK", new String(xlsx.content(), 0, 2));
    }
}
