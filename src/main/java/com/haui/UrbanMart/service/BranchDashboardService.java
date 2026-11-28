package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.response.BranchHourlyRevenueResponse;
import com.haui.UrbanMart.dto.response.BranchHourlyRevenueResponse.HourlyRevenuePoint;
import com.haui.UrbanMart.dto.response.BranchOrdersTodayResponse;
import com.haui.UrbanMart.dto.response.BranchRevenueTodayResponse;
import com.haui.UrbanMart.dto.response.BranchTopSellingProductResponse;
import com.haui.UrbanMart.entity.Branch;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.repository.BranchRepository;
import com.haui.UrbanMart.repository.OrderItemRepository;
import com.haui.UrbanMart.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BranchDashboardService {

    private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final DateTimeFormatter HOUR_FORMAT = DateTimeFormatter.ofPattern("HH:00");

    private final BranchRepository branchRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    @Transactional(readOnly = true)
    public BranchRevenueTodayResponse getRevenueToday(UUID accountId, UUID requestedBranchId) {
        Branch branch = requireBranch(accountId, requestedBranchId);
        LocalDate today = LocalDate.now(BUSINESS_TIME_ZONE);
        DateRange todayRange = range(today, today.plusDays(1));
        DateRange yesterdayRange = range(today.minusDays(1), today);

        BigDecimal todayRevenue = orderRepository.sumCompletedRevenue(
                branch.getId(), OrderStatus.COMPLETED, todayRange.start(), todayRange.end()
        );
        BigDecimal yesterdayRevenue = orderRepository.sumCompletedRevenue(
                branch.getId(), OrderStatus.COMPLETED,
                yesterdayRange.start(), yesterdayRange.end()
        );
        BigDecimal targetRevenue = branch.getTargetRevenue();
        BigDecimal achievement = targetRevenue.signum() == 0
                ? ZERO.setScale(1)
                : todayRevenue.multiply(BigDecimal.valueOf(100))
                        .divide(targetRevenue, 1, RoundingMode.HALF_UP);

        return new BranchRevenueTodayResponse(
                todayRevenue,
                yesterdayRevenue,
                growthRate(todayRevenue, yesterdayRevenue),
                todayRevenue.compareTo(yesterdayRevenue) >= 0,
                targetRevenue,
                achievement
        );
    }

    @Transactional(readOnly = true)
    public BranchHourlyRevenueResponse getHourlyRevenue(
            UUID accountId,
            UUID requestedBranchId,
            LocalDate date
    ) {
        Branch branch = requireBranch(accountId, requestedBranchId);
        LocalDate requestedDate = date == null ? LocalDate.now(BUSINESS_TIME_ZONE) : date;
        DateRange dateRange = range(requestedDate, requestedDate.plusDays(1));
        List<OrderItemRepository.HourlyRevenue> results =
                orderItemRepository.findHourlyRevenue(
                        branch.getId(), dateRange.start(), dateRange.end()
                );

        BigDecimal[] revenues = new BigDecimal[24];
        long[] orderCounts = new long[24];
        for (int hour = 0; hour < revenues.length; hour++) {
            revenues[hour] = ZERO;
        }
        for (OrderItemRepository.HourlyRevenue result : results) {
            revenues[result.getHour()] = result.getRevenue();
            orderCounts[result.getHour()] = result.getOrderCount();
        }

        List<HourlyRevenuePoint> hourlyData = new ArrayList<>(24);
        BigDecimal totalRevenue = ZERO;
        int peakHour = -1;
        for (int hour = 0; hour < revenues.length; hour++) {
            BigDecimal revenue = revenues[hour];
            totalRevenue = totalRevenue.add(revenue);
            if (peakHour < 0 || revenue.compareTo(revenues[peakHour]) > 0) {
                peakHour = hour;
            }
            hourlyData.add(new HourlyRevenuePoint(
                    HOUR_FORMAT.format(java.time.LocalTime.of(hour, 0)),
                    revenue,
                    orderCounts[hour]
            ));
        }
        String peakHourLabel = totalRevenue.signum() == 0
                ? null
                : HOUR_FORMAT.format(java.time.LocalTime.of(peakHour, 0));

        return new BranchHourlyRevenueResponse(
                requestedDate, totalRevenue, peakHourLabel, hourlyData
        );
    }

    @Transactional(readOnly = true)
    public BranchOrdersTodayResponse getOrdersToday(UUID accountId, UUID requestedBranchId) {
        Branch branch = requireBranch(accountId, requestedBranchId);
        LocalDate today = LocalDate.now(BUSINESS_TIME_ZONE);
        DateRange todayRange = range(today, today.plusDays(1));
        DateRange yesterdayRange = range(today.minusDays(1), today);

        OrderRepository.DailyOrderStatistics statistics =
                orderRepository.getDailyOrderStatistics(
                        branch.getId(),
                        OrderStatus.COMPLETED,
                        OrderStatus.CANCELLED,
                        todayRange.start(),
                        todayRange.end()
                );
        long totalOrders = valueOrZero(statistics.getTotalOrders());
        long completedOrders = valueOrZero(statistics.getCompletedOrders());
        long cancelledOrders = valueOrZero(statistics.getCancelledOrders());
        long yesterdayOrders =
                orderRepository.countByBranch_IdAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                        branch.getId(), yesterdayRange.start(), yesterdayRange.end()
                );
        BigDecimal completionRate = totalOrders == 0
                ? ZERO.setScale(1)
                : BigDecimal.valueOf(completedOrders)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(totalOrders), 1, RoundingMode.HALF_UP);

        return new BranchOrdersTodayResponse(
                totalOrders,
                0,
                totalOrders,
                completedOrders,
                cancelledOrders,
                completionRate,
                growthRate(BigDecimal.valueOf(totalOrders), BigDecimal.valueOf(yesterdayOrders))
        );
    }

    @Transactional(readOnly = true)
    public List<BranchTopSellingProductResponse> getTopSellingProducts(
            UUID accountId,
            UUID requestedBranchId,
            int limit,
            String period
    ) {
        Branch branch = requireBranch(accountId, requestedBranchId);
        LocalDate today = LocalDate.now(BUSINESS_TIME_ZONE);
        LocalDate startDate = switch (period) {
            case "TODAY" -> today;
            case "WEEK" -> today.with(DayOfWeek.MONDAY);
            case "MONTH" -> today.withDayOfMonth(1);
            default -> throw new BadRequestException("Không hỗ trợ kỳ thống kê: " + period);
        };
        DateRange dateRange = range(startDate, today.plusDays(1));

        return orderItemRepository.findTopSellingProducts(
                        branch.getId(), dateRange.start(), dateRange.end(), limit
                ).stream()
                .map(item -> new BranchTopSellingProductResponse(
                        item.getProductId(),
                        item.getSku(),
                        item.getProductName(),
                        item.getImageUrl(),
                        item.getQuantitySold(),
                        item.getTotalRevenue()
                ))
                .toList();
    }

    private Branch requireBranch(UUID accountId, UUID requestedBranchId) {
        Branch branch = branchRepository.findByAccount_Id(accountId)
                .orElseThrow(() -> new AccessDeniedException(
                        "Tài khoản không được gắn với chi nhánh"
                ));
        if (requestedBranchId != null && !branch.getId().equals(requestedBranchId)) {
            throw new AccessDeniedException("Không có quyền truy cập chi nhánh này");
        }
        return branch;
    }

    private DateRange range(LocalDate startDate, LocalDate endDate) {
        return new DateRange(
                startDate.atStartOfDay(BUSINESS_TIME_ZONE).toOffsetDateTime(),
                endDate.atStartOfDay(BUSINESS_TIME_ZONE).toOffsetDateTime()
        );
    }

    private BigDecimal growthRate(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) {
            return current.signum() == 0
                    ? ZERO.setScale(1)
                    : BigDecimal.valueOf(100).setScale(1);
        }
        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous, 1, RoundingMode.HALF_UP);
    }

    private long valueOrZero(Long value) {
        return value == null ? 0 : value;
    }

    private record DateRange(OffsetDateTime start, OffsetDateTime end) {
    }
}
