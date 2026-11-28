package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.response.BranchHourlyRevenueResponse;
import com.haui.UrbanMart.dto.response.BranchOrdersTodayResponse;
import com.haui.UrbanMart.dto.response.BranchRevenueTodayResponse;
import com.haui.UrbanMart.entity.Branch;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.repository.BranchRepository;
import com.haui.UrbanMart.repository.OrderItemRepository;
import com.haui.UrbanMart.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BranchDashboardServiceTest {

    @Test
    void revenueTodayIncludesComparisonAndBranchTarget() {
        UUID accountId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Branch branch = branch(branchId, "60000000.00");
        BranchRepository branches = mock(BranchRepository.class);
        OrderRepository orders = mock(OrderRepository.class);
        when(branches.findByAccount_Id(accountId)).thenReturn(Optional.of(branch));
        when(orders.sumCompletedRevenue(eq(branchId), eq(OrderStatus.COMPLETED), any(), any()))
                .thenReturn(new BigDecimal("45850000.00"))
                .thenReturn(new BigDecimal("40755000.00"));

        BranchRevenueTodayResponse response = service(branches, orders, mock(OrderItemRepository.class))
                .getRevenueToday(accountId, null);

        assertEquals(new BigDecimal("45850000.00"), response.todayRevenue());
        assertEquals(new BigDecimal("40755000.00"), response.yesterdayRevenue());
        assertEquals(new BigDecimal("12.5"), response.growthRate());
        assertEquals(new BigDecimal("76.4"), response.targetAchievementPercentage());
        assertEquals(new BigDecimal("60000000.00"), response.targetRevenue());
        assertTrue(response.isIncrease());
    }

    @Test
    void hourlyRevenueReturnsCompleteDayAndPeakHour() {
        UUID accountId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        BranchRepository branches = mock(BranchRepository.class);
        OrderItemRepository orderItems = mock(OrderItemRepository.class);
        OrderItemRepository.HourlyRevenue hourResult =
                mock(OrderItemRepository.HourlyRevenue.class);
        when(branches.findByAccount_Id(accountId)).thenReturn(Optional.of(branch(branchId, "0")));
        when(hourResult.getHour()).thenReturn(18);
        when(hourResult.getRevenue()).thenReturn(new BigDecimal("8420000.00"));
        when(hourResult.getOrderCount()).thenReturn(28L);
        when(orderItems.findHourlyRevenue(eq(branchId), any(), any()))
                .thenReturn(List.of(hourResult));

        BranchHourlyRevenueResponse response = service(
                branches, mock(OrderRepository.class), orderItems
        ).getHourlyRevenue(accountId, null, null);

        assertEquals(24, response.hourlyData().size());
        assertEquals("18:00", response.peakHour());
        assertEquals(new BigDecimal("8420000.00"), response.totalRevenue());
        assertEquals(28L, response.hourlyData().get(18).orderCount());
        assertEquals(BigDecimal.ZERO, response.hourlyData().get(0).revenue());
    }

    @Test
    void ordersTodayClassifiesExistingOrdersAsOnline() {
        UUID accountId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        BranchRepository branches = mock(BranchRepository.class);
        OrderRepository orders = mock(OrderRepository.class);
        OrderRepository.DailyOrderStatistics statistics =
                mock(OrderRepository.DailyOrderStatistics.class);
        when(branches.findByAccount_Id(accountId)).thenReturn(Optional.of(branch(branchId, "0")));
        when(statistics.getTotalOrders()).thenReturn(128L);
        when(statistics.getCompletedOrders()).thenReturn(125L);
        when(statistics.getCancelledOrders()).thenReturn(3L);
        when(orders.getDailyOrderStatistics(
                eq(branchId),
                eq(OrderStatus.COMPLETED),
                eq(OrderStatus.CANCELLED),
                any(),
                any()
        )).thenReturn(statistics);
        when(orders.countByBranch_IdAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                eq(branchId), any(OffsetDateTime.class), any(OffsetDateTime.class)
        )).thenReturn(118L);

        BranchOrdersTodayResponse response = service(
                branches, orders, mock(OrderItemRepository.class)
        ).getOrdersToday(accountId, null);

        assertEquals(128L, response.totalOrders());
        assertEquals(0L, response.posOrders());
        assertEquals(128L, response.onlineOrders());
        assertEquals(125L, response.completedOrders());
        assertEquals(new BigDecimal("97.7"), response.completionRate());
        assertEquals(new BigDecimal("8.5"), response.growthRate());
    }

    @Test
    void rejectsRequestedBranchThatDoesNotBelongToAccount() {
        UUID accountId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID otherBranchId = UUID.randomUUID();
        BranchRepository branches = mock(BranchRepository.class);
        when(branches.findByAccount_Id(accountId)).thenReturn(Optional.of(branch(branchId, "0")));

        assertThrows(AccessDeniedException.class, () -> service(
                branches, mock(OrderRepository.class), mock(OrderItemRepository.class)
        ).getRevenueToday(accountId, otherBranchId));
    }

    private BranchDashboardService service(
            BranchRepository branches,
            OrderRepository orders,
            OrderItemRepository orderItems
    ) {
        return new BranchDashboardService(branches, orders, orderItems);
    }

    private Branch branch(UUID id, String targetRevenue) {
        Branch branch = new Branch();
        branch.setId(id);
        branch.setTargetRevenue(new BigDecimal(targetRevenue));
        return branch;
    }
}
